import "dotenv/config";
import { z } from "zod";

const listaSeparadaPorComas = (valor: string): string[] =>
  valor
    .split(",")
    .map((elemento) => elemento.trim())
    .filter((elemento) => elemento.length > 0);

const esquemaEntorno = z.object({
  NODE_ENV: z.enum(["development", "test", "production"]).default("development"),
  PORT: z.coerce.number().int().min(1).max(65535).default(3000),
  FIREBASE_PROJECT_ID: z.string().min(1).default("sago-minutas"),
  FIREBASE_SERVICE_ACCOUNT_BASE64: z.string().default(""),
  FIREBASE_STORAGE_BUCKET: z.string().default(""),
  ADMIN_EMAILS: z.string().default("").transform(listaSeparadaPorComas),
  // Seguridad: por defecto NADIE se auto-registra. Un gerente debe dar de alta el email
  // (POST /api/v1/usuarios) o estar en ADMIN_EMAILS. Solo para demos se puede activar.
  PERMITIR_AUTO_REGISTRO: z
    .string()
    .default("false")
    .transform((valor) => valor.trim().toLowerCase() === "true"),
  CORS_ORIGINS: z
    .string()
    .min(1)
    .default("http://localhost:5173,http://localhost:3000")
    .transform(listaSeparadaPorComas),
  // WP20 (Fase 5): IA Gemini. La key solo vive en el servidor (.env/Render), nunca en la app.
  GEMINI_API_KEY: z.string().default(""),
  GEMINI_MODEL: z.string().min(1).default("gemini-3.5-flash-lite"),
  GEMINI_TIMEOUT_MS: z.coerce.number().int().min(1000).max(120000).default(15000),
  // WP20 (Fase 5): colas. "firestore" = fallback local/tests; "rabbitmq" = CloudAMQP.
  EVENTOS_MODO: z.enum(["firestore", "rabbitmq"]).default("firestore"),
  RABBITMQ_URL: z.string().default(""),
  RABBITMQ_EXCHANGE: z.string().min(1).default("sago.eventos"),
  RABBITMQ_QUEUE: z.string().min(1).default("sago.minutas.eventos"),
  SAGO_CONSUMER: z.enum(["on", "off"]).default("on"),
});

const resultado = esquemaEntorno.safeParse(process.env);

if (!resultado.success) {
  const detalles = resultado.error.issues
    .map((issue) => `  - ${issue.path.join(".") || "(raiz)"}: ${issue.message}`)
    .join("\n");
  console.error(`[env] Variables de entorno invalidas:\n${detalles}`);
  process.exit(1);
}

export const env = resultado.data;
export type Env = typeof env;