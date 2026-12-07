import { useEffect, useRef, useState } from "react";
import { onAuthStateChanged } from "firebase/auth";
import logoSago from "./logosago.png";
import Dashboard from "./Dashboard";
import { auth } from "./firebase";
import { cerrarSesionFirebase, loginConGoogle, obtenerMiPerfil } from "./api/auth";
import { setTokenProvider, setUnauthorizedHandler } from "./api/client";

function mensajeLogin(error) {
  const code = error?.code || "";
  if (code === "auth/popup-closed-by-user") return "Se cerró la ventana de Google antes de iniciar sesión.";
  if (code === "auth/cancelled-popup-request") return "La solicitud de inicio de sesion fue cancelada.";
  if (code === "auth/popup-blocked") return "El navegador bloqueo la ventana de Google. Permite ventanas emergentes.";
  if (code === "USUARIO_NO_REGISTRADO") return "Este correo no existe.";
  if (error?.status === 403) return error.message || "No tienes permiso para acceder al panel.";
  if (error?.status === 401) return "No se pudo validar tu sesión con la API.";
  if (error?.status === 0) return error.message || "No se pudo conectar con la API.";
  return error?.message || "No se pudo iniciar sesión.";
}

function App() {
  const [usuario, setUsuario] = useState(null);
  const [cargando, setCargando] = useState(true);
  const [entrando, setEntrando] = useState(false);
  const [error, setError] = useState("");
  const loginEnCurso = useRef(false);

  useEffect(() => {
    // El cliente HTTP pide el ID token vigente a Firebase en cada request.
    setTokenProvider(async () => {
      const actual = auth.currentUser;
      if (!actual) return null;
      return actual.getIdToken();
    });

    setUnauthorizedHandler(() => {
      if (loginEnCurso.current) return;
      void cerrarSesionFirebase()
        .catch(() => {})
        .finally(() => {
          setUsuario(null);
          setError("Tu sesión expiró. Inicia sesión de nuevo.");
          setCargando(false);
        });
    });

    const unsub = onAuthStateChanged(auth, async (firebaseUser) => {
      if (loginEnCurso.current) return;
      if (!firebaseUser) {
        setUsuario(null);
        setCargando(false);
        return;
      }
      try {
        const perfil = await obtenerMiPerfil();
        if (perfil.rol !== "gerente") {
          await cerrarSesionFirebase().catch(() => {});
          setUsuario(null);
          setError("Tu cuenta no tiene rol de gerente para este panel.");
        } else {
          setUsuario(perfil);
          setError("");
        }
      } catch (e) {
        await cerrarSesionFirebase().catch(() => {});
        setUsuario(null);
        setError(mensajeLogin(e));
      } finally {
        setCargando(false);
      }
    });

    return () => {
      unsub();
      setTokenProvider(null);
      setUnauthorizedHandler(null);
    };
  }, []);

  const handleLogin = async () => {
    loginEnCurso.current = true;
    setEntrando(true);
    setError("");
    try {
      const perfil = await loginConGoogle();
      if (perfil.rol !== "gerente") {
        await cerrarSesionFirebase().catch(() => {});
        setUsuario(null);
        setError("Tu cuenta no tiene rol de gerente para este panel.");
        return;
      }
      setUsuario(perfil);
    } catch (e) {
      await cerrarSesionFirebase().catch(() => {});
      setUsuario(null);
      setError(mensajeLogin(e));
    } finally {
      loginEnCurso.current = false;
      setEntrando(false);
      setCargando(false);
    }
  };

  const handleSalir = async () => {
    setError("");
    await cerrarSesionFirebase().catch(() => {});
    setUsuario(null);
  };

  if (cargando) {
    return (
      <div className="sago-container">
        <div className="sago-card">
          <p className="sago-subtitle" style={{ margin: 0 }}>
            Cargando sesión...
          </p>
        </div>
      </div>
    );
  }

  if (usuario) {
    return <Dashboard alSalir={handleSalir} usuario={usuario} />;
  }

  return (
    <div className="sago-container">
      <div className="sago-card">
        <div className="logo-container">
          <div className="logo-glow"></div>
          <img src={logoSago} alt="Logo SAGO" className="sago-logo" />
        </div>

        <h1 className="sago-title">SAGO</h1>
        <p className="sago-subtitle">Panel Gerencial de Minutas</p>

        <button className="sago-button" onClick={handleLogin} disabled={entrando}>
          {entrando ? "Conectando..." : "Continuar con Google"}
        </button>

        {error ? <p className="sago-error" role="alert">{error}</p> : null}
        <p className="sago-help">Acceso solo para cuentas con rol gerente.</p>
      </div>
    </div>
  );
}

export default App;
