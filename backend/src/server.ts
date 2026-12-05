import { createApp } from "./app";
import { env } from "./config/env";
import { cerrarCola } from "./config/queue";
import { arrancarConsumidor } from "./eventos/eventos.consumer";
import type { ConsumidorActivo } from "./eventos/eventos.consumer";

const app = createApp();

const server = app.listen(env.PORT, () => {
  console.log(`SAGO API escuchando en el puerto ${env.PORT} (${env.NODE_ENV})`);
  console.log(`Documentacion: http://localhost:${env.PORT}/docs`);
  console.log(`Contrato:      http://localhost:${env.PORT}/openapi.json`);
});

// El consumidor se conecta en segundo plano: un broker caido no retrasa el arranque.
let consumidor: ConsumidorActivo | null = null;
let apagando = false;

void arrancarConsumidor()
  .then(async (activo) => {
    if (apagando) {
      await activo?.detener();
      return;
    }
    consumidor = activo;
  })
  .catch((error: unknown) => {
    console.error("[eventos] no se pudo arrancar el consumidor:", error);
  });

async function apagar(senal: string): Promise<void> {
  if (apagando) {
    return;
  }
  apagando = true;
  console.log(`${senal} recibida, cerrando servidor...`);

  if (consumidor) {
    await consumidor.detener();
    consumidor = null;
  }
  await cerrarCola();

  server.close(() => {
    console.log("Servidor cerrado");
    process.exit(0);
  });
}

process.on("SIGTERM", () => {
  void apagar("SIGTERM");
});
process.on("SIGINT", () => {
  void apagar("SIGINT");
});
