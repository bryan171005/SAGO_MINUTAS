// Cliente HTTP unico del panel. Toda la app pasa por aqui para hablar con la
// API SAGO; el SDK de Firebase solo se usa para Auth (ver firebase.js/auth.js).

const API_URL = (import.meta.env.VITE_API_URL || "http://localhost:3000/api/v1").replace(/\/$/, "");

let tokenProvider = null;
let unauthorizedHandler = null;

export function setTokenProvider(provider) {
  tokenProvider = provider;
}

export function setUnauthorizedHandler(handler) {
  unauthorizedHandler = handler;
}

export class ApiError extends Error {
  constructor(message, { status = 0, code = "NETWORK_ERROR", details = null } = {}) {
    super(message);
    this.name = "ApiError";
    this.status = status;
    this.code = code;
    this.details = details;
  }
}

async function parseBody(response) {
  const text = await response.text();
  if (!text) return null;
  try {
    return JSON.parse(text);
  } catch {
    return text;
  }
}

function messageForStatus(status, payload) {
  const serverMessage = payload?.error?.message || payload?.message;
  if (typeof serverMessage === "string" && serverMessage.trim()) return serverMessage;
  if (status === 401) return "Tu sesion expiro o no es valida. Inicia sesion de nuevo.";
  if (status === 403) return "No tienes permiso para acceder a este recurso.";
  if (status >= 500) return "El servidor tuvo un problema. Intenta mas tarde.";
  return "No se pudo completar la solicitud.";
}

export async function apiRequest(path, { method = "GET", body, auth = true, headers = {} } = {}) {
  const token = auth && tokenProvider ? await tokenProvider() : null;
  const finalHeaders = { ...headers };

  if (body !== undefined) {
    finalHeaders["Content-Type"] = finalHeaders["Content-Type"] || "application/json";
  }
  if (token) {
    finalHeaders.Authorization = `Bearer ${token}`;
  }

  let response;
  try {
    response = await fetch(`${API_URL}${path.startsWith("/") ? path : `/${path}`}`, {
      method,
      headers: finalHeaders,
      body: body === undefined ? undefined : JSON.stringify(body),
    });
  } catch (error) {
    throw new ApiError("No se pudo conectar con la API.", {
      status: 0,
      code: "NETWORK_ERROR",
      details: error?.message || String(error),
    });
  }

  const payload = await parseBody(response);

  if (!response.ok) {
    const code = payload?.error?.code || `HTTP_${response.status}`;
    const err = new ApiError(messageForStatus(response.status, payload), {
      status: response.status,
      code,
      details: payload?.error?.details ?? null,
    });
    // Solo invalidar la sesion en requests autenticados: un 401 de login debe
    // mostrar el mensaje real (token invalido, usuario inactivo, etc.).
    if (response.status === 401 && auth && unauthorizedHandler) {
      unauthorizedHandler(err);
    }
    throw err;
  }

  return payload;
}

export { API_URL };
