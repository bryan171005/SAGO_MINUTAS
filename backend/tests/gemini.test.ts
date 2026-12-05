import { describe, expect, it, vi } from "vitest";
import { construirPromptResumen, crearGeneradorGemini } from "../src/config/gemini";

const ENTRADA = {
  clienteNombre: "Acme",
  vendedorNombre: "Juan Perez",
  fecha: "02/12/2026",
  hora: "20:15:00",
  actividades: ["talacheo", "semaforeo"],
  detalles: "Se revisaron llantas y se recolecto desecho.",
};

describe("generador Gemini (WP20)", () => {
  it("construye el prompt solo con datos de la minuta", () => {
    const prompt = construirPromptResumen(ENTRADA);

    expect(prompt).toContain("Cliente: Acme");
    expect(prompt).toContain("Vendedor: Juan Perez");
    expect(prompt).toContain("Fecha: 02/12/2026");
    expect(prompt).toContain("Actividades: talacheo, semaforeo");
    expect(prompt).not.toContain("@");
    expect(prompt).not.toContain("uid");
  });

  it("devuelve el texto cuando Gemini responde bien", async () => {
    const fetchFn = vi.fn<typeof fetch>().mockResolvedValue(
      new Response(
        JSON.stringify({
          candidates: [{ content: { parts: [{ text: "  Resumen profesional.  " }] } }],
        }),
        { status: 200, headers: { "Content-Type": "application/json" } },
      ),
    );

    const generador = crearGeneradorGemini({
      apiKey: "clave-prueba",
      modelo: "gemini-test",
      timeoutMs: 5000,
      fetchFn,
    });

    await expect(generador.generar(ENTRADA)).resolves.toBe("Resumen profesional.");
    expect(fetchFn).toHaveBeenCalledOnce();
    const [url, init] = fetchFn.mock.calls[0] as [string, RequestInit];
    expect(url).toContain("gemini-test:generateContent");
    expect((init.headers as Record<string, string>)["x-goog-api-key"]).toBe("clave-prueba");
    const cuerpo = JSON.parse(String(init.body)) as {
      generationConfig: { maxOutputTokens: number };
    };
    expect(cuerpo.generationConfig.maxOutputTokens).toBeGreaterThanOrEqual(512);
  });

  it("ignora las partes de thinking y solo devuelve el resumen", async () => {
    const fetchFn = vi.fn<typeof fetch>().mockResolvedValue(
      new Response(
        JSON.stringify({
          candidates: [
            {
              content: {
                parts: [
                  { thought: true, text: "Razonamiento interno que no debe salir." },
                  { text: "Resumen final para el usuario." },
                ],
              },
            },
          ],
        }),
        { status: 200, headers: { "Content-Type": "application/json" } },
      ),
    );

    const generador = crearGeneradorGemini({
      apiKey: "clave-prueba",
      modelo: "gemini-test",
      timeoutMs: 5000,
      fetchFn,
    });

    await expect(generador.generar(ENTRADA)).resolves.toBe("Resumen final para el usuario.");
  });

  it("falla cuando la respuesta no trae texto utilizable", async () => {
    const fetchFn = vi.fn<typeof fetch>().mockResolvedValue(
      new Response(JSON.stringify({ candidates: [{ content: { parts: [] } }] }), { status: 200 }),
    );
    const generador = crearGeneradorGemini({
      apiKey: "clave-prueba",
      modelo: "gemini-test",
      timeoutMs: 5000,
      fetchFn,
    });

    await expect(generador.generar(ENTRADA)).rejects.toThrow(/no devolvio un resumen utilizable/i);
  });

  it("falla con mensaje claro ante timeout", async () => {
    const fetchFn = vi.fn<typeof fetch>().mockImplementation((_url, init) => {
      return new Promise((_resolve, reject) => {
        const signal = (init as RequestInit).signal as AbortSignal;
        signal.addEventListener("abort", () => {
          const err = new Error("aborted");
          err.name = "AbortError";
          reject(err);
        });
      });
    });

    const generador = crearGeneradorGemini({
      apiKey: "clave-prueba",
      modelo: "gemini-test",
      timeoutMs: 5,
      fetchFn,
    });

    await expect(generador.generar(ENTRADA)).rejects.toThrow(/no respondio a tiempo/i);
  });

  it("falla si falta la API key", async () => {
    const generador = crearGeneradorGemini({
      apiKey: "",
      modelo: "gemini-test",
      timeoutMs: 5000,
      fetchFn: vi.fn<typeof fetch>(),
    });

    await expect(generador.generar(ENTRADA)).rejects.toThrow(/GEMINI_API_KEY/i);
  });
});
