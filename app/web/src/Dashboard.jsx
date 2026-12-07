import { useCallback, useEffect, useMemo, useState } from "react";
import "./Dashboard.css";
import ReporteMinutasModal from "./components/ReporteMinutasModal";
import { listarTodasLasMinutas, cambiarEstatusMinuta, eliminarMinuta } from "./api/minutas";
import { crearCliente, desactivarCliente, listarClientes } from "./api/clientes";
import { crearUsuario, desactivarUsuario, listarUsuarios } from "./api/usuarios";

const inputStyle = {
  width: "100%",
  padding: "10px",
  borderRadius: "6px",
  border: "1px solid rgba(255,255,255,0.1)",
  backgroundColor: "#111315",
  color: "#ffffff",
  boxSizing: "border-box",
};

const labelStyle = {
  display: "block",
  color: "#888e93",
  fontSize: "0.85rem",
  marginBottom: "5px",
};

const cardStyle = {
  flex: "1",
  minWidth: "300px",
  background: "#171a1c",
  padding: "25px",
  borderRadius: "12px",
  border: "1px solid rgba(255,255,255,0.03)",
  height: "fit-content",
};

function actividadesTexto(actividades = {}) {
  const tareas = [];
  if (actividades.talachear) tareas.push("Talacha");
  if (actividades.recolectarDesecho) tareas.push("Rec. Desecho");
  if (actividades.recolectarRenovado) tareas.push("Rec. Renovado");
  if (actividades.semaforear) tareas.push("Semaforeo");
  return tareas.join(", ") || "Ninguna";
}

function normalizarMinuta(m) {
  const latitud = Number(m.ubicacion?.latitud) || 0;
  const longitud = Number(m.ubicacion?.longitud) || 0;
  return {
    id: m.id,
    cliente: m.clienteNombre || m.cliente || "Sin Cliente",
    vendedor: m.vendedorNombre || m.vendedor || "No asignado",
    fecha: m.fecha || "---",
    fechaISO: m.fechaISO || "",
    hora: m.hora || "---",
    detalles: m.detalles || "Sin detalles adicionales",
    actividadesTexto: actividadesTexto(m.actividades),
    estatus: m.estatus || "Pendiente",
    foto: m.fotoUrl || null,
    latitud,
    longitud,
    ubicacionTexto: m.ubicacion?.texto || "",
    resumenIA: m.resumenIA || "",
    resumenIAAt: m.resumenIAAt || null,
  };
}

function normalizarCliente(c) {
  return {
    id: c.id,
    nombre: c.nombreEmpresa || c.nombre || "Sin nombre",
    contacto: c.contactoPrincipal || c.contacto || "Sin contacto",
    telefono: c.telefono || "Sin teléfono",
    ciudad: c.ciudad || c.direccion || "Sin ciudad",
    unidadesTotales: c.unidadesTotales ?? 0,
  };
}

function mensajeDeError(error) {
  return error?.message || "No se pudo completar la operación.";
}

function Dashboard({ alSalir, usuario }) {
  const [seccionActiva, setSeccionActiva] = useState("Todas las Minutas");
  const [minutasDatos, setMinutasDatos] = useState([]);
  const [usuariosDatos, setUsuariosDatos] = useState([]);
  const [clientesDatos, setClientesDatos] = useState([]);
  const [mostrarReportes, setMostrarReportes] = useState(false);

  const [cargando, setCargando] = useState(true);
  const [error, setError] = useState("");
  const [aviso, setAviso] = useState("");
  const [ocupado, setOcupado] = useState(false);

  // Filtros de búsqueda
  const [filtroCliente, setFiltroCliente] = useState("");
  const [filtroVendedor, setFiltroVendedor] = useState("");

  // Formulario de nuevo usuario
  const [nuevoNombre, setNuevoNombre] = useState("");
  const [nuevoEmail, setNuevoEmail] = useState("");
  const [nuevoRol, setNuevoRol] = useState("operador");

  // Formulario de nuevo cliente
  const [nombreEmpresa, setNombreEmpresa] = useState("");
  const [contactoPrincipal, setContactoPrincipal] = useState("");
  const [telefonoCliente, setTelefonoCliente] = useState("");
  const [ciudadCliente, setCiudadCliente] = useState("");
  const [unidadesTotales, setUnidadesTotales] = useState("");

  const [minutaSeleccionada, setMinutaSeleccionada] = useState(null);

  const cargarDatos = useCallback(async ({ silencioso = false } = {}) => {
    if (!silencioso) setCargando(true);
    setError("");
    try {
      const [minutas, clientes, usuarios] = await Promise.all([
        listarTodasLasMinutas(),
        listarClientes(),
        listarUsuarios(),
      ]);
      setMinutasDatos(minutas.map(normalizarMinuta));
      setClientesDatos(clientes.map(normalizarCliente));
      setUsuariosDatos(usuarios);
    } catch (e) {
      setError(mensajeDeError(e));
    } finally {
      if (!silencioso) setCargando(false);
    }
  }, []);

  useEffect(() => {
    void cargarDatos();
  }, [cargarDatos]);

  const refrescarMinuta = (minuta) => {
    if (!minuta) return;
    const actualizada = normalizarMinuta(minuta);
    setMinutasDatos((prev) => prev.map((m) => (m.id === actualizada.id ? actualizada : m)));
    setMinutaSeleccionada((prev) => (prev && prev.id === actualizada.id ? actualizada : prev));
  };

  const resolverConAviso = (texto) => {
    setAviso("");
    setAviso(texto);
    window.setTimeout(() => setAviso(""), 5000);
  };

  const cambiarEstatus = async (minuta, estatus) => {
    if (!minuta) return;
    setOcupado(true);
    setError("");
    try {
      const actualizada = await cambiarEstatusMinuta(minuta.id, estatus);
      refrescarMinuta(actualizada);
      resolverConAviso(
        estatus === "Autorizado"
          ? `Minuta de "${minuta.cliente}" autorizada correctamente.`
          : `Minuta de "${minuta.cliente}" rechazada.`,
      );
    } catch (e) {
      setError(mensajeDeError(e));
    } finally {
      setOcupado(false);
    }
  };

  const eliminarMinutaHandler = async (minuta) => {
    if (!minuta) return;
    const nombre = minuta.cliente || "este cliente";
    if (!window.confirm(`¿Eliminar la minuta de ${nombre}? Esta acción no se puede deshacer.`)) return;
    setOcupado(true);
    setError("");
    try {
      await eliminarMinuta(minuta.id);
      setMinutasDatos((prev) => prev.filter((m) => m.id !== minuta.id));
      setMinutaSeleccionada((prev) => (prev?.id === minuta.id ? null : prev));
      resolverConAviso(`Minuta de ${nombre} eliminada.`);
    } catch (e) {
      setError(mensajeDeError(e));
    } finally {
      setOcupado(false);
    }
  };

  // Crear Usuario (la API genera uid; ya no se manejan contrasenas)
  const crearUsuarioHandler = async (e) => {
    e.preventDefault();
    setAviso("");
    setError("");
    if (!nuevoNombre.trim()) return setError("Escribe el nombre del usuario.");
    if (!nuevoEmail.trim()) return setError("Escribe el correo del usuario.");
    if (!/^\S+@\S+\.\S+$/.test(nuevoEmail.trim())) return setError("El correo no es válido.");

    setOcupado(true);
    try {
      await crearUsuario({
        nombre: nuevoNombre.trim(),
        email: nuevoEmail.trim(),
        rol: nuevoRol,
      });
      setNuevoNombre("");
      setNuevoEmail("");
      setNuevoRol("operador");
      await cargarDatos({ silencioso: true });
      resolverConAviso("Usuario registrado con éxito. Ya puede entrar con Google.");
    } catch (e) {
      setError(mensajeDeError(e));
    } finally {
      setOcupado(false);
    }
  };

  const eliminarUsuarioHandler = async (u) => {
    if (!window.confirm(`¿Dar de baja a ${u.nombre}? Dejará de tener acceso al sistema.`)) return;
    setOcupado(true);
    setError("");
    try {
      await desactivarUsuario(u.uid);
      await cargarDatos({ silencioso: true });
      resolverConAviso(`Se dio de baja a ${u.nombre}.`);
    } catch (e) {
      setError(mensajeDeError(e));
    } finally {
      setOcupado(false);
    }
  };

  // Crear Cliente (NuevoCliente: nombre, direccion, contacto)
  const crearClienteHandler = async (e) => {
    e.preventDefault();
    setAviso("");
    setError("");
    if (!nombreEmpresa.trim()) return setError("Escribe el nombre de la empresa o flota.");
    if (!contactoPrincipal.trim()) return setError("Escribe el contacto principal.");
    if (!ciudadCliente.trim()) return setError("Escribe la dirección o ciudad del cliente.");

    setOcupado(true);
    try {
      await crearCliente({
        nombre: nombreEmpresa.trim(),
        direccion: ciudadCliente.trim(),
        contacto: contactoPrincipal.trim(),
        telefono: telefonoCliente.trim() || null,
        unidadesTotales: unidadesTotales === "" ? null : Number(unidadesTotales),
      });
      setNombreEmpresa("");
      setContactoPrincipal("");
      setTelefonoCliente("");
      setCiudadCliente("");
      setUnidadesTotales("");
      await cargarDatos({ silencioso: true });
      resolverConAviso("Cliente registrado con éxito. Ya está disponible en la App Móvil.");
    } catch (e) {
      setError(mensajeDeError(e));
    } finally {
      setOcupado(false);
    }
  };

  const eliminarClienteHandler = async (c) => {
    if (!window.confirm(`¿Dar de baja a "${c.nombre}" del catálogo de clientes?`)) return;
    setOcupado(true);
    setError("");
    try {
      await desactivarCliente(c.id);
      await cargarDatos({ silencioso: true });
      resolverConAviso(`Se dio de baja a ${c.nombre}.`);
    } catch (e) {
      setError(mensajeDeError(e));
    } finally {
      setOcupado(false);
    }
  };

  const minutasFiltradas = useMemo(() => {
    return minutasDatos.filter((minuta) => {
      if (seccionActiva === "Pendientes de Revisión" && minuta.estatus !== "Pendiente") return false;
      if (seccionActiva === "Historial Autorizado" && minuta.estatus !== "Autorizado") return false;

      const cumpleCliente = minuta.cliente.toLowerCase().includes(filtroCliente.toLowerCase());
      const cumpleVendedor = minuta.vendedor.toLowerCase().includes(filtroVendedor.toLowerCase());
      return cumpleCliente && cumpleVendedor;
    });
  }, [minutasDatos, seccionActiva, filtroCliente, filtroVendedor]);

  const totalPendientes = minutasDatos.filter((m) => m.estatus === "Pendiente").length;
  const totalAutorizadas = minutasDatos.filter((m) => m.estatus === "Autorizado").length;
  const totalRechazadas = minutasDatos.filter((m) => m.estatus === "Rechazado").length;

  const subtituloSeccion =
    seccionActiva === "Control de Usuarios"
      ? "Administración de personal"
      : seccionActiva === "Control de Clientes"
        ? "Catálogo de empresas y flotas sincronizado con la App Móvil"
        : "Control y validación de reportes de llantas";

  return (
    <div className="dashboard-container">
      {/* Barra Lateral */}
      <aside className="sidebar">
        <div className="sidebar-brand">
          <span>SAGO DASHBOARD</span>
        </div>
        <ul className="menu-list">
          <li className={`menu-item ${seccionActiva === "Todas las Minutas" ? "active" : ""}`} onClick={() => setSeccionActiva("Todas las Minutas")}>
            Todas las Minutas
          </li>
          <li className={`menu-item ${seccionActiva === "Pendientes de Revisión" ? "active" : ""}`} onClick={() => setSeccionActiva("Pendientes de Revisión")}>
            Pendientes de Revisión
          </li>
          <li className={`menu-item ${seccionActiva === "Historial Autorizado" ? "active" : ""}`} onClick={() => setSeccionActiva("Historial Autorizado")}>
            Historial Autorizado
          </li>
          <li className={`menu-item ${seccionActiva === "Control de Clientes" ? "active" : ""}`} onClick={() => setSeccionActiva("Control de Clientes")} style={{ borderTop: "1px solid rgba(255,255,255,0.05)", marginTop: "15px", paddingTop: "15px" }}>
            🚛 Control de Clientes
          </li>
          <li className={`menu-item ${seccionActiva === "Control de Usuarios" ? "active" : ""}`} onClick={() => setSeccionActiva("Control de Usuarios")}>
            ⚙️ Control de Usuarios
          </li>
          <li className="menu-item" onClick={alSalir} style={{ marginTop: "auto", color: "#8B141A" }}>
            Cerrar Sesión
          </li>
        </ul>
      </aside>

      {/* Contenido Principal */}
      <main className="main-content">
        <header className="header-panel" style={{ display: "flex", justifyContent: "space-between", alignItems: "center", flexWrap: "wrap", gap: "15px" }}>
          <div>
            <h1 style={{ margin: 0, fontSize: "1.8rem" }}>{seccionActiva}</h1>
            <p style={{ margin: "5px 0 0 0", color: "#888e93" }}>{subtituloSeccion}</p>
            {usuario ? <p style={{ margin: "4px 0 0 0", color: "#5f666b", fontSize: "0.82rem" }}>{usuario.email}</p> : null}
          </div>

          <div style={{ display: "flex", gap: "10px", alignItems: "center" }}>
            <button
              type="button"
              className="action-btn"
              onClick={() => void cargarDatos({ silencioso: true })}
              disabled={ocupado}
            >
              ⟳ Actualizar
            </button>
            <button
              onClick={() => setMostrarReportes(true)}
              style={{
                backgroundColor: "#8B141A",
                color: "#ffffff",
                padding: "10px 18px",
                borderRadius: "8px",
                border: "1px solid rgba(255,255,255,0.1)",
                cursor: "pointer",
                fontWeight: "600",
                fontSize: "0.95rem",
              }}
            >
              📄 Generar Reporte PDF
            </button>
          </div>
        </header>

        {error ? (
          <div className="panel-alert error" role="alert">{error}</div>
        ) : null}
        {aviso ? (
          <div className="panel-alert ok" role="status">{aviso}</div>
        ) : null}
        {cargando ? (
          <div className="panel-alert info">Cargando datos desde la API...</div>
        ) : null}

        {seccionActiva === "Control de Clientes" ? (
          /* CONTROL DE CLIENTES */
          <div style={{ display: "flex", gap: "30px", flexDirection: "row", flexWrap: "wrap" }}>
            <div style={cardStyle}>
              <h3 style={{ margin: "0 0 20px 0", color: "#ffffff" }}>Registrar Nuevo Cliente</h3>
              <form onSubmit={crearClienteHandler}>
                <div style={{ marginBottom: "15px" }}>
                  <label style={labelStyle}>Nombre de la Empresa / Flota:</label>
                  <input type="text" placeholder="Ej. Setramex Transportes" value={nombreEmpresa} onChange={(e) => setNombreEmpresa(e.target.value)} style={inputStyle} />
                </div>

                <div style={{ marginBottom: "15px" }}>
                  <label style={labelStyle}>Contacto Principal:</label>
                  <input type="text" placeholder="Ej. Luis Rivera" value={contactoPrincipal} onChange={(e) => setContactoPrincipal(e.target.value)} style={inputStyle} />
                </div>

                <div style={{ marginBottom: "15px" }}>
                  <label style={labelStyle}>Teléfono:</label>
                  <input type="text" placeholder="Ej. 871788428" value={telefonoCliente} onChange={(e) => setTelefonoCliente(e.target.value)} style={inputStyle} />
                </div>

                <div style={{ display: "flex", gap: "10px", marginBottom: "25px" }}>
                  <div style={{ flex: 2 }}>
                    <label style={labelStyle}>Dirección / Ciudad:</label>
                    <input type="text" placeholder="Ej. Torreón" value={ciudadCliente} onChange={(e) => setCiudadCliente(e.target.value)} style={inputStyle} />
                  </div>
                  <div style={{ flex: 1 }}>
                    <label style={labelStyle}>Unidades:</label>
                    <input type="number" min="0" placeholder="650" value={unidadesTotales} onChange={(e) => setUnidadesTotales(e.target.value)} style={inputStyle} />
                  </div>
                </div>

                <button type="submit" className="action-btn" disabled={ocupado} style={{ width: "100%", padding: "12px", backgroundColor: "#8B141A", border: "none", fontWeight: "600", color: "#fff" }}>
                  Guardar Cliente
                </button>
              </form>
            </div>

            <div className="table-container" style={{ flex: "2", minWidth: "450px", margin: 0 }}>
              <h3 style={{ margin: "0 0 20px 0", color: "#ffffff" }}>Clientes Registrados ({clientesDatos.length})</h3>
              <table className="sago-table">
                <thead>
                  <tr>
                    <th>Empresa / Flota</th>
                    <th>Contacto</th>
                    <th>Teléfono</th>
                    <th>Ciudad</th>
                    <th>Unidades</th>
                    <th>Acción</th>
                  </tr>
                </thead>
                <tbody>
                  {clientesDatos.length === 0 ? (
                    <tr><td colSpan="6" style={{ textAlign: "center", color: "#888e93", padding: "20px" }}>No hay clientes registrados.</td></tr>
                  ) : (
                    clientesDatos.map((cli) => (
                      <tr key={cli.id}>
                        <td style={{ fontWeight: "600" }}>{cli.nombre}</td>
                        <td>{cli.contacto}</td>
                        <td style={{ color: "#888e93" }}>{cli.telefono}</td>
                        <td>{cli.ciudad}</td>
                        <td style={{ color: "#d4af37", fontWeight: "600" }}>{cli.unidadesTotales}</td>
                        <td>
                          <button className="action-btn" style={{ borderColor: "#8B141A", color: "#E21C24" }} disabled={ocupado} onClick={() => eliminarClienteHandler(cli)}>
                            Dar de baja
                          </button>
                        </td>
                      </tr>
                    ))
                  )}
                </tbody>
              </table>
            </div>
          </div>
        ) : seccionActiva === "Control de Usuarios" ? (
          /* CONTROL DE USUARIOS */
          <div style={{ display: "flex", gap: "30px", flexDirection: "row", flexWrap: "wrap" }}>
            <div style={cardStyle}>
              <h3 style={{ margin: "0 0 20px 0", color: "#ffffff" }}>Registrar Nuevo Personal</h3>
              <form onSubmit={crearUsuarioHandler}>
                <div style={{ marginBottom: "15px" }}>
                  <label style={labelStyle}>Nombre Completo:</label>
                  <input type="text" placeholder="Ej. Juan Pérez" value={nuevoNombre} onChange={(e) => setNuevoNombre(e.target.value)} style={inputStyle} />
                </div>

                <div style={{ marginBottom: "15px" }}>
                  <label style={labelStyle}>Correo (cuenta de Google):</label>
                  <input type="email" placeholder="Ej. juan@gmail.com" value={nuevoEmail} onChange={(e) => setNuevoEmail(e.target.value)} style={inputStyle} />
                </div>

                <div style={{ marginBottom: "25px" }}>
                  <label style={labelStyle}>Rol Asignado:</label>
                  <select value={nuevoRol} onChange={(e) => setNuevoRol(e.target.value)} style={inputStyle}>
                    <option value="operador">Operador</option>
                    <option value="gerente">Gerente / Administrador</option>
                  </select>
                </div>
                <button type="submit" className="action-btn" disabled={ocupado} style={{ width: "100%", padding: "12px", backgroundColor: "#8B141A", border: "none", fontWeight: "600", color: "#fff" }}>
                  Autorizar Acceso
                </button>
              </form>
            </div>

            <div className="table-container" style={{ flex: "2", minWidth: "450px", margin: 0 }}>
              <h3 style={{ margin: "0 0 20px 0", color: "#ffffff" }}>Personal Activo ({usuariosDatos.length})</h3>
              <table className="sago-table">
                <thead>
                  <tr>
                    <th>Nombre</th>
                    <th>Correo</th>
                    <th>Rol</th>
                    <th>Fecha de Alta</th>
                    <th>Acción</th>
                  </tr>
                </thead>
                <tbody>
                  {usuariosDatos.length === 0 ? (
                    <tr><td colSpan="5" style={{ textAlign: "center", color: "#888e93", padding: "20px" }}>No hay usuarios registrados.</td></tr>
                  ) : (
                    usuariosDatos.map((u) => (
                      <tr key={u.uid}>
                        <td style={{ fontWeight: "600" }}>{u.nombre}</td>
                        <td style={{ color: "#888e93" }}>{u.email}</td>
                        <td><span className="badge autorizado" style={{ color: u.rol === "gerente" ? "#d4af37" : "#28a745" }}>{u.rol}</span></td>
                        <td style={{ color: "#888e93" }}>{formatearFecha(u.fechaAlta)}</td>
                        <td><button className="action-btn" style={{ borderColor: "#8B141A", color: "#E21C24" }} disabled={ocupado} onClick={() => eliminarUsuarioHandler(u)}>Dar de Baja</button></td>
                      </tr>
                    ))
                  )}
                </tbody>
              </table>
            </div>
          </div>
        ) : (
          /* TABLA DE MINUTAS CON EVIDENCIA FOTOGRÁFICA Y GPS */
          <>
            <div className="stats-grid">
              <div className="stat-card">
                <span style={{ color: "#888e93" }}>Minutas Mostradas</span>
                <div className="stat-value" style={{ color: "#ffffff" }}>{minutasFiltradas.length}</div>
              </div>
              <div className="stat-card">
                <span style={{ color: "#888e93" }}>Por Autorizar (Total)</span>
                <div className="stat-value" style={{ color: "#E21C24" }}>{totalPendientes}</div>
              </div>
              <div className="stat-card">
                <span style={{ color: "#888e93" }}>Autorizadas</span>
                <div className="stat-value" style={{ color: "#28a745" }}>{totalAutorizadas}</div>
              </div>
              <div className="stat-card">
                <span style={{ color: "#888e93" }}>Rechazadas</span>
                <div className="stat-value" style={{ color: "#d4af37" }}>{totalRechazadas}</div>
              </div>
            </div>

            <div style={{ display: "flex", gap: "15px", marginBottom: "20px", background: "#171a1c", padding: "15px 20px", borderRadius: "8px", border: "1px solid rgba(255, 255, 255, 0.03)" }}>
              <div style={{ flex: 1 }}>
                <label style={labelStyle}>Buscar por Empresa:</label>
                <input type="text" placeholder="Ej. Transportes JUSA..." value={filtroCliente} onChange={(e) => setFiltroCliente(e.target.value)} style={inputStyle} />
              </div>
              <div style={{ flex: 1 }}>
                <label style={labelStyle}>Buscar por Trabajador:</label>
                <input type="text" placeholder="Ej. Bryan Hernandez..." value={filtroVendedor} onChange={(e) => setFiltroVendedor(e.target.value)} style={inputStyle} />
              </div>
            </div>

            <div className="table-container">
              <table className="sago-table">
                <thead>
                  <tr>
                    <th>Fecha/Hora</th>
                    <th>Cliente</th>
                    <th>Operador/Vendedor</th>
                    <th>Actividades</th>
                    <th>Detalles</th>
                    <th>Evidencia</th>
                    <th>Estatus</th>
                    <th>Acciones</th>
                  </tr>
                </thead>
                <tbody>
                  {minutasFiltradas.length === 0 ? (
                    <tr><td colSpan="8" style={{ textAlign: "center", color: "#888e93", padding: "30px" }}>No hay minutas.</td></tr>
                  ) : (
                    minutasFiltradas.map((minuta) => (
                      <tr key={minuta.id}>
                        <td>
                          <div style={{ fontSize: "0.95rem" }}>{minuta.fecha}</div>
                          <div style={{ fontSize: "0.8rem", color: "#888e93" }}>{minuta.hora}</div>
                        </td>
                        <td style={{ fontWeight: "600" }}>
                          {minuta.cliente} {minuta.latitud !== 0 && <span title="Ubicación GPS registrada">📍</span>}
                        </td>
                        <td>{minuta.vendedor}</td>
                        <td style={{ color: "#d4af37", fontSize: "0.9rem" }}>{minuta.actividadesTexto}</td>
                        <td style={{ maxWidth: "180px", whiteSpace: "nowrap", overflow: "hidden", textOverflow: "ellipsis" }}>
                          {minuta.detalles}
                        </td>
                        <td>
                          {minuta.foto ? (
                            <img
                              src={minuta.foto}
                              alt="Evidencia"
                              onClick={() => setMinutaSeleccionada(minuta)}
                              style={{ width: "46px", height: "46px", objectFit: "cover", borderRadius: "6px", cursor: "pointer", border: "1px solid rgba(255,255,255,0.15)" }}
                              title="Clic para ampliar foto"
                            />
                          ) : (
                            <span style={{ color: "#888e93", fontSize: "0.8rem" }}>Sin foto</span>
                          )}
                        </td>
                        <td><span className={`badge ${minuta.estatus.toLowerCase()}`}>{minuta.estatus}</span></td>
                        <td>
                          <div style={{ display: "flex", gap: "8px", alignItems: "center" }}>
                            <button className="action-btn" onClick={() => setMinutaSeleccionada(minuta)}>
                              Ver info
                            </button>
                            {minuta.estatus === "Pendiente" ? (
                              <>
                                <button className="action-btn" style={{ backgroundColor: "#8B141A", borderColor: "#8B141A" }} disabled={ocupado} onClick={() => cambiarEstatus(minuta, "Autorizado")}>
                                  Validar
                                </button>
                                <button className="action-btn" style={{ borderColor: "#8B141A", color: "#E21C24", padding: "6px 10px" }} disabled={ocupado} onClick={() => cambiarEstatus(minuta, "Rechazado")}>
                                  Rechazar
                                </button>
                                <button className="action-btn" style={{ borderColor: "#555", color: "#bbb", padding: "6px 10px" }} disabled={ocupado} onClick={() => eliminarMinutaHandler(minuta)}>
                                  Eliminar
                                </button>
                              </>
                            ) : minuta.estatus === "Autorizado" ? (
                              <>
                                <span style={{ color: "#28a745", fontSize: "0.9rem", display: "flex", alignItems: "center" }}>? Listo</span>
                                <button className="action-btn" style={{ borderColor: "#555", color: "#bbb", padding: "6px 10px" }} disabled={ocupado} onClick={() => eliminarMinutaHandler(minuta)}>
                                  Eliminar
                                </button>
                              </>
                            ) : (
                              <>
                                <span style={{ color: "#E21C24", fontSize: "0.9rem", display: "flex", alignItems: "center" }}>? Rechazada</span>
                                <button className="action-btn" style={{ borderColor: "#555", color: "#bbb", padding: "6px 10px" }} disabled={ocupado} onClick={() => eliminarMinutaHandler(minuta)}>
                                  Eliminar
                                </button>
                              </>
                            )}
                          </div>
                        </td>
                      </tr>
                    ))
                  )}
                </tbody>
              </table>
            </div>
          </>
        )}

        {/* MODAL DETALLES CON EVIDENCIA FOTOGRÁFICA Y MAPA GPS */}
        {minutaSeleccionada && (
          <div style={{ position: "fixed", top: 0, left: 0, width: "100%", height: "100%", backgroundColor: "rgba(0, 0, 0, 0.75)", display: "flex", justifyContent: "center", alignItems: "center", zIndex: 1000, padding: "20px", boxSizing: "border-box" }}>
            <div style={{ background: "#171a1c", border: "1px solid rgba(255,255,255,0.08)", padding: "30px", borderRadius: "12px", width: "90%", maxWidth: "600px", maxHeight: "90vh", overflowY: "auto", boxShadow: "0 20px 40px rgba(0,0,0,0.5)", color: "#ffffff" }}>
              <div style={{ display: "flex", alignItems: "center", marginBottom: "20px", borderBottom: "1px solid rgba(255,255,255,0.05)", paddingBottom: "15px" }}>
                <h2 style={{ margin: 0, fontSize: "1.4rem" }}>Resumen Completo de la Minuta</h2>
                <button onClick={() => setMinutaSeleccionada(null)} style={{ background: "transparent", border: "none", color: "#888e93", fontSize: "1.5rem", cursor: "pointer", marginLeft: "auto" }}>&times;</button>
              </div>
              <div style={{ display: "grid", gridTemplateColumns: "1fr 1fr", gap: "15px", marginBottom: "20px" }}>
                <div>
                  <label style={{ color: "#888e93", fontSize: "0.85rem" }}>Cliente / Empresa</label>
                  <p style={{ margin: "5px 0 0 0", fontWeight: "bold", fontSize: "1.1rem" }}>{minutaSeleccionada.cliente}</p>
                </div>
                <div>
                  <label style={{ color: "#888e93", fontSize: "0.85rem" }}>Estatus del Reporte</label>
                  <div style={{ marginTop: "5px" }}>
                    <span className={`badge ${minutaSeleccionada.estatus.toLowerCase()}`}>{minutaSeleccionada.estatus}</span>
                  </div>
                </div>
                <div>
                  <label style={{ color: "#888e93", fontSize: "0.85rem" }}>Registrado Por</label>
                  <p style={{ margin: "5px 0 0 0", color: "#ffffff" }}>{minutaSeleccionada.vendedor}</p>
                </div>
                <div>
                  <label style={{ color: "#888e93", fontSize: "0.85rem" }}>Fecha y Hora</label>
                  <p style={{ margin: "5px 0 0 0", color: "#ffffff" }}>{minutaSeleccionada.fecha} a las {minutaSeleccionada.hora}</p>
                </div>
              </div>
              <div style={{ marginBottom: "20px", background: "#111315", padding: "12px", borderRadius: "6px" }}>
                <label style={{ color: "#888e93", fontSize: "0.85rem" }}>Actividades en Llantas</label>
                <p style={{ margin: "5px 0 0 0", color: "#d4af37", fontWeight: "500" }}>{minutaSeleccionada.actividadesTexto}</p>
              </div>
              <div style={{ marginBottom: "20px" }}>
                <label style={{ color: "#888e93", fontSize: "0.85rem" }}>Detalles Completos de Inspección</label>
                <div style={{ margin: "5px 0 0 0", color: "#ffffff", background: "#111315", padding: "15px", borderRadius: "6px", border: "1px solid rgba(255,255,255,0.03)", lineHeight: "1.5", maxHeight: "130px", overflowY: "auto", whiteSpace: "pre-wrap" }}>
                  {minutaSeleccionada.detalles}
                </div>
              </div>

              {minutaSeleccionada.resumenIA ? (
                <div style={{ marginBottom: "20px" }}>
                  <label style={{ color: "#888e93", fontSize: "0.85rem" }}>Resumen IA (servidor)</label>
                  <div style={{ margin: "5px 0 0 0", color: "#cfe3ff", background: "#0f1d2e", padding: "15px", borderRadius: "6px", border: "1px solid rgba(80,140,255,0.25)", lineHeight: "1.5", whiteSpace: "pre-wrap" }}>
                    {minutaSeleccionada.resumenIA}
                  </div>
                </div>
              ) : null}

              {/* EVIDENCIA FOTOGRÁFICA EN EL MODAL */}
              <div style={{ marginBottom: "20px" }}>
                <label style={{ color: "#888e93", fontSize: "0.85rem" }}>Evidencia Fotográfica Adjunta</label>
                <div style={{ marginTop: "8px", background: "#111315", padding: "12px", borderRadius: "8px", border: "1px solid rgba(255,255,255,0.05)", textAlign: "center" }}>
                  {minutaSeleccionada.foto ? (
                    <img src={minutaSeleccionada.foto} alt="Evidencia de inspección" style={{ maxWidth: "100%", maxHeight: "280px", borderRadius: "6px", objectFit: "contain" }} />
                  ) : (
                    <p style={{ margin: "15px 0", color: "#888e93", fontSize: "0.9rem" }}>📷 Esta minuta no contiene fotografía adjunta.</p>
                  )}
                </div>
              </div>

              {/* UBICACIÓN GPS Y MAPA EN EL MODAL */}
              <div style={{ marginBottom: "25px" }}>
                <label style={{ color: "#888e93", fontSize: "0.85rem" }}>Ubicación de la Visita (GPS)</label>
                <div style={{ marginTop: "8px", padding: "12px", backgroundColor: "#111315", borderRadius: "8px", border: "1px solid rgba(255,255,255,0.05)" }}>
                  {minutaSeleccionada.latitud !== 0 && minutaSeleccionada.longitud !== 0 ? (
                    <>
                      <p style={{ margin: "0 0 10px 0", fontSize: "0.9rem", fontWeight: "600", color: "#ffffff" }}>
                        📍 {minutaSeleccionada.ubicacionTexto || `${minutaSeleccionada.latitud}, ${minutaSeleccionada.longitud}`}
                      </p>

                      <iframe
                        title={`mapa-${minutaSeleccionada.id}`}
                        width="100%"
                        height="190"
                        style={{ border: 0, borderRadius: "6px" }}
                        loading="lazy"
                        src={`https://www.openstreetmap.org/export/embed.html?bbox=${minutaSeleccionada.longitud - 0.004}%2C${minutaSeleccionada.latitud - 0.004}%2C${minutaSeleccionada.longitud + 0.004}%2C${minutaSeleccionada.latitud + 0.004}&layer=mapnik&marker=${minutaSeleccionada.latitud}%2C${minutaSeleccionada.longitud}`}
                      />

                      <div style={{ marginTop: "10px", display: "flex", justifyContent: "space-between", alignItems: "center" }}>
                        <span style={{ fontSize: "0.78rem", color: "#888e93" }}>
                          Coords: {minutaSeleccionada.latitud.toFixed(5)}, {minutaSeleccionada.longitud.toFixed(5)}
                        </span>
                        <a href={`https://www.google.com/maps?q=${minutaSeleccionada.latitud},${minutaSeleccionada.longitud}`} target="_blank" rel="noopener noreferrer" style={{ fontSize: "0.85rem", color: "#d4af37", fontWeight: "600", textDecoration: "none" }}>
                          Abrir ubicación en Google Maps ↗
                        </a>
                      </div>
                    </>
                  ) : (
                    <p style={{ margin: "10px 0", color: "#888e93", fontSize: "0.9rem", textAlign: "center" }}>📍 Esta minuta no cuenta con coordenadas GPS registradas.</p>
                  )}
                </div>
              </div>

              <div style={{ display: "flex", gap: "10px", justifyContent: "end" }}>
                <button className="action-btn" onClick={() => setMinutaSeleccionada(null)}>Cerrar Ventana</button>
                {minutaSeleccionada.estatus === "Pendiente" && (
                  <>
                    <button className="action-btn" style={{ borderColor: "#8B141A", color: "#E21C24" }} disabled={ocupado} onClick={() => cambiarEstatus(minutaSeleccionada, "Rechazado")}>Rechazar</button>
                    <button className="action-btn" style={{ backgroundColor: "#28a745", borderColor: "#28a745" }} disabled={ocupado} onClick={() => cambiarEstatus(minutaSeleccionada, "Autorizado")}>Validar Reporte</button>
                  </>
                )}
              </div>
            </div>
          </div>
        )}

        {/* MODAL GENERADOR DE REPORTES PDF / CSV */}
        {mostrarReportes && (
          <ReporteMinutasModal
            minutas={minutasDatos}
            onClose={() => setMostrarReportes(false)}
          />
        )}
      </main>
    </div>
  );
}

function formatearFecha(valor) {
  if (!valor) return "---";
  const fecha = new Date(valor);
  if (Number.isNaN(fecha.getTime())) return valor;
  return fecha.toLocaleDateString("es-MX", { year: "numeric", month: "2-digit", day: "2-digit" });
}

export default Dashboard;
