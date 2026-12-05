import cors from "cors";
import express from "express";
import type { Express } from "express";
import { authRouter } from "./auth/auth.routes";
import { clientesRouter } from "./clientes/clientes.routes";
import { corsOptions } from "./config/cors";
import { docsRouter, openapiJson } from "./config/swagger";
import { eventosRouter } from "./eventos/eventos.routes";
import { errorHandler, notFound } from "./middlewares/error";
import { metricasRouter } from "./metricas/metricas.routes";
import { minutasRouter } from "./minutas/minutas.routes";
import { healthRouter } from "./routes/health";
import { usuariosCatalogoRouter } from "./usuarios/usuarios.catalogo.routes";

export function createApp(): Express {
  const app = express();

  app.disable("x-powered-by");
  app.use(cors(corsOptions));
  app.use(express.json({ limit: "1mb" }));

  app.get("/openapi.json", openapiJson);
  app.use("/docs", docsRouter);
  app.use("/health", healthRouter);
  app.use("/api/v1/auth", authRouter);
  app.use("/api/v1/minutas", minutasRouter);
  app.use("/api/v1/clientes", clientesRouter);
  app.use("/api/v1/usuarios", usuariosCatalogoRouter);
  app.use("/api/v1/metricas", metricasRouter);
  app.use("/api/v1/eventos", eventosRouter);

  app.use(notFound);
  app.use(errorHandler);

  return app;
}
