import { env } from "./env";

export interface EntradaResumen {
  clienteNombre: string | null;
  vendedorNombre: string | null;
  fecha: string;
  hora: string;
  actividades: string[];
  detalles: string;
}

export interface GeneradorResumen {
  generar(entrada: EntradaResumen): Promise<string>;
  readonly modelo: string;
}

const PROMPT_SISTEMA =
  "Redacta un resumen profesional en espanol, en un solo parrafo de maximo 90 palabras, " +
  "usando unicamente los datos proporcionados. No inventes clientes, fechas ni actividades. " +
  "No incluyas correos, telefonos ni identificadores internos.";

const MAX_CARACTERES_RESUMEN = 1200;

export function construirPromptResumen(entrada: EntradaResumen): string {
  const actividades = entrada.actividades.length > 0 ? entrada.actividades.join(", ") : "ninguna";
  const detalles = entrada.detalles.trim() || "sin detalles";
  return [
    `Cliente: ${entrada.clienteNombre ?? "no especificado"}`,
    `Vendedor: ${entrada.vendedorNombre ?? "no especificado"}`,
    `Fecha: ${entrada.fecha}`,
    `Hora: ${entrada.hora}`,
    `Actividades: ${actividades}`,
    `Notas: ${detalles}`,
  ].join("\n");
}

type FetchFn = typeof fetch;

export interface OpcionesGemini {
  apiKey: string;
  modelo: string;
  timeoutMs: number;
  fetchFn?: FetchFn;
}

function extraerTextoRespuesta(payload: unknown): string | null {
  if (typeof payload !== "object" || payload === null) return null;
  const candidates = (payload as { candidates?: unknown }).candidates;
  if (!Array.isArray(candidates) || candidates.length === 0) return null;
  const content = (candidates[0] as { content?: unknown }).content;
  if (typeof content !== "object" || content === null) return null;
  const parts = (content as { parts?: unknown }).parts;
  if (!Array.isArray(parts)) return null;
  const textos = parts
    .map((part) => {
      if (typeof part !== "object" || part === null) return null;
      // Gemini 2.5 puede devolver partes de "thinking"; no forman parte del resumen.
      if ((part as { thought?: unknown }).thought === true) return null;
      const text = (part as { text?: unknown }).text;
      return typeof text === "string" ? text.trim() : null;
    })
    .filter((text): text is string => Boolean(text));
  if (textos.length === 0) return null;
  return textos.join(" ").trim();
}

export function crearGeneradorGemini(opciones: OpcionesGemini): GeneradorResumen {
  const fetchFn = opciones.fetchFn ?? fetch;
  return {
    modelo: opciones.modelo,
    async generar(entrada: EntradaResumen): Promise<string> {
      if (!opciones.apiKey) {
        throw new Error("GEMINI_API_KEY no configurada");
      }

      const url = `https://generativelanguage.googleapis.com/v1beta/models/${encodeURIComponent(opciones.modelo)}:generateContent`;
      const controlador = new AbortController();
      const timeout = setTimeout(() => controlador.abort(), opciones.timeoutMs);
      try {
        const respuesta = await fetchFn(url, {
          method: "POST",
          headers: {
            "Content-Type": "application/json",
            "x-goog-api-key": opciones.apiKey,
          },
          body: JSON.stringify({
            systemInstruction: { parts: [{ text: PROMPT_SISTEMA }] },
            contents: [{ role: "user", parts: [{ text: construirPromptResumen(entrada) }] }],
            generationConfig: {
              temperature: 0.3,
              // Margen para el "thinking" de Gemini 2.5; el resumen final se valida aparte.
              maxOutputTokens: 1024,
            },
          }),
          signal: controlador.signal,
        });

        if (!respuesta.ok) {
          throw new Error(`Gemini respondio ${respuesta.status}`);
        }

        const payload = (await respuesta.json()) as unknown;
        const texto = extraerTextoRespuesta(payload);
        if (!texto) {
          throw new Error("Gemini no devolvio un resumen utilizable");
        }
        if (texto.length > MAX_CARACTERES_RESUMEN) {
          throw new Error("Gemini devolvio un resumen demasiado largo");
        }
        return texto;
      } catch (error) {
        if (error instanceof Error && error.name === "AbortError") {
          throw new Error("Gemini no respondio a tiempo");
        }
        throw error;
      } finally {
        clearTimeout(timeout);
      }
    },
  };
}

let instancia: GeneradorResumen | null = null;

/** Instancia lazy: no valida la key al importar (los tests inyectan un generador fake). */
export function obtenerGeneradorGemini(): GeneradorResumen {
  if (!instancia) {
    instancia = crearGeneradorGemini({
      apiKey: env.GEMINI_API_KEY,
      modelo: env.GEMINI_MODEL,
      timeoutMs: env.GEMINI_TIMEOUT_MS,
    });
  }
  return instancia;
}

/** Alias conveniente para inyectar por defecto (falla con mensaje claro si falta GEMINI_API_KEY). */
export const generadorGemini: GeneradorResumen = {
  get modelo() {
    return obtenerGeneradorGemini().modelo;
  },
  generar(entrada: EntradaResumen): Promise<string> {
    return obtenerGeneradorGemini().generar(entrada);
  },
};

/** Solo para pruebas. */
export function reiniciarGeneradorGemini(): void {
  instancia = null;
}
