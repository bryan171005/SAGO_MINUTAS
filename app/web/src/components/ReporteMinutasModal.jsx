import React, { useState, useMemo } from "react";
import jsPDF from "jspdf";
import autoTable from "jspdf-autotable";
import logoSago from "../logosago.png";
import { generarResumenMinuta } from "../api/minutas";

// Cuantos resumenes se piden al backend por reporte. El endpoint es uno por
// minuta, asi que se acota para que el PDF no tarde una eternidad.
const MAX_RESUMENES_IA = 12;

export default function ReporteMinutasModal({ minutas = [], onClose }) {
  // 1. Estados de "Elegir Filtro"
  const [fechaInicio, setFechaInicio] = useState("");
  const [fechaFin, setFechaFin] = useState("");
  const [clienteSeleccionado, setClienteSeleccionado] = useState("TODOS");
  const [asesorSeleccionado, setAsesorSeleccionado] = useState("TODOS");

  // 2. Estados de "Otras Opciones"
  const [filtroEstatus, setFiltroEstatus] = useState("TODAS"); // 'TODAS' | 'Pendiente' | 'Autorizado' | 'Rechazado'
  const [soloConGPS, setSoloConGPS] = useState(false);
  const [incluirFotos, setIncluirFotos] = useState(true);
  const [incluirIA, setIncluirIA] = useState(true);
  const [formato, setFormato] = useState("PDF"); // 'PDF' | 'CSV'

  // Estados del analisis con IA (servidor)
  const [analizandoIA, setAnalizandoIA] = useState(false);
  const [recomendacionIA, setRecomendacionIA] = useState("");

  // Listas unicas dinamicas desde las minutas
  const clientesUnicos = useMemo(() => {
    const set = new Set(minutas.map((m) => m.cliente).filter(Boolean));
    return ["TODOS", ...Array.from(set)];
  }, [minutas]);

  const asesoresUnicos = useMemo(() => {
    const set = new Set(minutas.map((m) => m.vendedor).filter(Boolean));
    return ["TODOS", ...Array.from(set)];
  }, [minutas]);

  // Normaliza fecha "DD/MM/YYYY" o ISO para comparar rangos
  const parseFechaMinuta = (fechaStr) => {
    if (!fechaStr || fechaStr === "---") return null;
    if (fechaStr.includes("/")) {
      const [d, m, y] = fechaStr.split(" ")[0].split("/");
      return new Date(`${y}-${m}-${d}T00:00:00`);
    }
    const parsed = new Date(fechaStr);
    return isNaN(parsed) ? null : parsed;
  };

  // Filtrado en tiempo real
  const minutasFiltradas = useMemo(() => {
    return minutas.filter((m) => {
      if (clienteSeleccionado !== "TODOS" && m.cliente !== clienteSeleccionado) return false;
      if (asesorSeleccionado !== "TODOS" && m.vendedor !== asesorSeleccionado) return false;
      if (filtroEstatus !== "TODAS" && (m.estatus || "Pendiente") !== filtroEstatus) return false;
      if (soloConGPS && (!m.latitud || m.latitud === 0)) return false;

      if (fechaInicio || fechaFin) {
        const fMinuta = parseFechaMinuta(m.fecha);
        if (fMinuta) {
          if (fechaInicio && fMinuta < new Date(`${fechaInicio}T00:00:00`)) return false;
          if (fechaFin && fMinuta > new Date(`${fechaFin}T23:59:59`)) return false;
        }
      }
      return true;
    });
  }, [minutas, clienteSeleccionado, asesorSeleccionado, filtroEstatus, soloConGPS, fechaInicio, fechaFin]);

  // Respaldo local: siempre disponible, sin red ni claves.
  const generarDiagnosticoLocalRespaldo = (listaMinutas) => {
    const total = listaMinutas.length;
    let talachas = 0;
    let semaforeos = 0;
    let desechos = 0;
    let renovados = 0;
    const conteoClientes = {};

    listaMinutas.forEach((m) => {
      const act = (m.actividadesTexto || "").toLowerCase();
      if (act.includes("talacha")) talachas++;
      if (act.includes("semaforeo")) semaforeos++;
      if (act.includes("desecho")) desechos++;
      if (act.includes("renovado")) renovados++;
      const cli = m.cliente || "Sin cliente";
      conteoClientes[cli] = (conteoClientes[cli] || 0) + 1;
    });

    const clienteMayorActividad = Object.entries(conteoClientes).sort((a, b) => b[1] - a[1])[0];

    return [
      `Hallazgos operativos (${total} minutas analizadas):`,
      `- Distribución de servicios: ${semaforeos} inspecciones de semaforeo, ${talachas} talachas correctivas, ${renovados} recolecciones de renovado y ${desechos} de desecho.`,
      clienteMayorActividad
        ? `- Mayor concentración operativa detectada en ${clienteMayorActividad[0]} (${clienteMayorActividad[1]} registros).`
        : "",
      "Recomendaciones técnicas SAGO:",
      "- Incrementar frecuencia de semaforeo preventivo en flotas con alta incidencia de talacha para detectar bajas presiones antes de falla estructural.",
      "- Auditar carcasas enviadas a desecho vs. renovado para maximizar el índice de renovabilidad de la flota.",
      "- Validar cierres de minutas pendientes con evidencia fotográfica y geolocalización para trazabilidad completa.",
    ]
      .filter(Boolean)
      .join("\n");
  };

  const componerDiagnostico = (resumenes, listaMinutas) => {
    const total = listaMinutas.length;
    const lineas = [
      `Diagnóstico ejecutivo generado por el servidor (${resumenes.length} de ${total} minutas con resumen IA):`,
      ...resumenes.map(({ minuta, resumen }) => `- ${minuta.cliente} (${minuta.fecha}): ${resumen.replace(/\s+/g, " ").trim()}`),
      "",
      "Recomendaciones técnicas SAGO:",
      "- Priorizar el cierre de minutas pendientes con evidencia fotográfica y GPS para completar la trazabilidad.",
      "- Revisar las flotas con mayor volumen de talacha para adelantar mantenimiento preventivo.",
      "- Comparar recolecciones de renovado contra desecho y ajustar la política de reutilización de llantas.",
    ];
    return lineas.join("\n");
  };

  /**
   * IA del lado servidor: pide a la API el resumen de cada minuta filtrada.
   * El backend llama a Gemini, lo cachea y devuelve `resumenIA`; el navegador
   * nunca maneja una API key.
   */
  const consultarIA = async (listaMinutas) => {
    setAnalizandoIA(true);
    try {
      const seleccion = listaMinutas.slice(0, MAX_RESUMENES_IA);
      const resumenes = [];

      for (const minuta of seleccion) {
        try {
          const actualizada = await generarResumenMinuta(minuta.id);
          const resumen = actualizada?.resumenIA;
          if (resumen && resumen.trim()) {
            resumenes.push({ minuta, resumen });
          }
        } catch (error) {
          console.warn(`Sin resumen IA para la minuta ${minuta.id}:`, error?.message);
        }
      }

      const texto = resumenes.length
        ? componerDiagnostico(resumenes, listaMinutas)
        : generarDiagnosticoLocalRespaldo(listaMinutas);

      setRecomendacionIA(texto);
      return texto;
    } finally {
      setAnalizandoIA(false);
    }
  };

  // Boton de previsualizacion en pantalla antes de descargar
  const handlePrevisualizarIA = async () => {
    if (minutasFiltradas.length === 0) {
      alert("No hay minutas filtradas para analizar.");
      return;
    }
    await consultarIA(minutasFiltradas);
  };

  // Helper para cargar el logo en jsPDF
  const cargarImagenLogo = (src) =>
    new Promise((resolve) => {
      const img = new Image();
      img.crossOrigin = "Anonymous";
      img.onload = () => resolve(img);
      img.onerror = () => resolve(null);
      img.src = src;
    });

  // Convierte una foto remota (Firebase Storage) a dataURL para incrustarla.
  // Si Storage no manda CORS, se omite la foto y el PDF sigue saliendo.
  const cargarFotoDataUrl = async (url) => {
    if (!url) return null;
    if (url.startsWith("data:")) return url;
    try {
      const respuesta = await fetch(url, { mode: "cors" });
      if (!respuesta.ok) return null;
      const blob = await respuesta.blob();
      return await new Promise((resolve) => {
        const lector = new FileReader();
        lector.onloadend = () => resolve(typeof lector.result === "string" ? lector.result : null);
        lector.onerror = () => resolve(null);
        lector.readAsDataURL(blob);
      });
    } catch (error) {
      console.warn("No se pudo incrustar una foto en el PDF:", error?.message);
      return null;
    }
  };

  // Generacion del PDF Ejecutivo
  const generarPDF = async () => {
    if (minutasFiltradas.length === 0) {
      alert("No hay minutas que coincidan con los filtros seleccionados.");
      return;
    }

    let textoIAFinal = "";
    if (incluirIA) {
      textoIAFinal = recomendacionIA || (await consultarIA(minutasFiltradas)) || "";
    }

    const doc = new jsPDF("p", "mm", "letter");
    const pageWidth = doc.internal.pageSize.getWidth();
    const imgLogo = await cargarImagenLogo(logoSago);

    // Encabezado corporativo SAGO
    doc.setFillColor(27, 54, 93);
    doc.rect(0, 0, pageWidth, 28, "F");

    let textoX = 14;
    if (imgLogo) {
      try {
        doc.addImage(imgLogo, "PNG", 12, 4, 20, 20);
        textoX = 36;
      } catch (errorLogo) {
        console.warn("No se pudo incrustar el logo en el PDF", errorLogo);
      }
    }

    doc.setTextColor(255, 255, 255);
    doc.setFontSize(16);
    doc.setFont("helvetica", "bold");
    doc.text("SAGO MINUTAS - REPORTE EJECUTIVO DE VISITAS", textoX, 13);

    doc.setFontSize(9.5);
    doc.setFont("helvetica", "normal");
    const subtitulo = `Cliente: ${clienteSeleccionado} | Estatus: ${filtroEstatus} | Total registros: ${minutasFiltradas.length}`;
    doc.text(subtitulo, textoX, 21);

    // Bloque de KPIs rapidos
    const total = minutasFiltradas.length;
    const autorizadas = minutasFiltradas.filter((m) => m.estatus === "Autorizado").length;
    const pendientes = minutasFiltradas.filter((m) => m.estatus === "Pendiente").length;
    const conGPS = minutasFiltradas.filter((m) => m.latitud && m.latitud !== 0).length;

    doc.setTextColor(30, 41, 59);
    doc.setFontSize(10);
    doc.setFont("helvetica", "bold");
    doc.text(
      `Resumen:  Total: ${total}   |   Autorizadas: ${autorizadas}   |   Pendientes: ${pendientes}   |   Con GPS: ${conGPS}`,
      14,
      36,
    );

    let inicioTablaY = 41;

    // Bloque de Diagnostico y Recomendaciones IA
    if (incluirIA && textoIAFinal) {
      const lineasIA = doc.splitTextToSize(textoIAFinal, pageWidth - 36);
      const altoCaja = lineasIA.length * 4.2 + 12;

      doc.setFillColor(240, 244, 248);
      doc.setDrawColor(27, 54, 93);
      doc.roundedRect(14, 40, pageWidth - 28, altoCaja, 2, 2, "FD");

      doc.setTextColor(27, 54, 93);
      doc.setFontSize(9.5);
      doc.setFont("helvetica", "bold");
      doc.text("DIAGNÓSTICO Y RECOMENDACIONES TÉCNICAS (IA DEL SERVIDOR)", 18, 46);

      doc.setTextColor(30, 41, 59);
      doc.setFontSize(8.3);
      doc.setFont("helvetica", "normal");
      doc.text(lineasIA, 18, 52);

      inicioTablaY = 40 + altoCaja + 6;
    }

    // Tabla principal de minutas
    const rows = minutasFiltradas.map((m, idx) => [
      idx + 1,
      `${m.fecha || "S/F"}\n${m.hora || ""}`,
      m.cliente || "Sin cliente",
      m.vendedor || "N/A",
      m.estatus || "Pendiente",
      m.ubicacionTexto
        ? `${m.ubicacionTexto}\n(${Number(m.latitud).toFixed(4)}, ${Number(m.longitud).toFixed(4)})`
        : m.latitud !== 0
          ? `Coords: ${Number(m.latitud).toFixed(4)}, ${Number(m.longitud).toFixed(4)}`
          : "Sin GPS",
      `${m.actividadesTexto && m.actividadesTexto !== "Ninguna" ? `[${m.actividadesTexto}] ` : ""}${m.detalles || "Sin observaciones"}`,
    ]);

    autoTable(doc, {
      startY: inicioTablaY,
      head: [["#", "Fecha/Hora", "Cliente", "Asesor", "Estatus", "Ubicación GPS", "Actividades y Detalles"]],
      body: rows,
      styles: { fontSize: 8, cellPadding: 2.5, overflow: "linebreak" },
      headStyles: { fillColor: [27, 54, 93], textColor: 255, fontStyle: "bold" },
      alternateRowStyles: { fillColor: [248, 250, 252] },
      columnStyles: {
        0: { cellWidth: 8 },
        1: { cellWidth: 23 },
        2: { cellWidth: 28 },
        3: { cellWidth: 25 },
        4: { cellWidth: 20 },
        5: { cellWidth: 38 },
        6: { cellWidth: "auto" },
      },
    });

    // Anexo de Evidencia Fotografica
    if (incluirFotos) {
      const minutasConFoto = minutasFiltradas.filter((m) => m.foto);
      if (minutasConFoto.length > 0) {
        const fotosCargadas = await Promise.all(
          minutasConFoto.slice(0, 20).map(async (m) => ({ minuta: m, dataUrl: await cargarFotoDataUrl(m.foto) })),
        );
        const conImagen = fotosCargadas.filter((f) => f.dataUrl);

        if (conImagen.length > 0) {
          doc.addPage();
          doc.setFillColor(27, 54, 93);
          doc.rect(0, 0, pageWidth, 18, "F");
          doc.setTextColor(255, 255, 255);
          doc.setFontSize(13);
          doc.setFont("helvetica", "bold");
          doc.text("ANEXO DE EVIDENCIA FOTOGRÁFICA Y GEOLOCALIZACIÓN", 14, 12);

          let yPos = 26;
          conImagen.forEach(({ minuta: m, dataUrl }, index) => {
            if (yPos > 225) {
              doc.addPage();
              yPos = 20;
            }

            doc.setDrawColor(203, 213, 225);
            doc.roundedRect(14, yPos, pageWidth - 28, 46, 2, 2);

            try {
              const formatoImagen = dataUrl.startsWith("data:image/png") ? "PNG" : "JPEG";
              doc.addImage(dataUrl, formatoImagen, 17, yPos + 3, 40, 40);
            } catch {
              doc.setFontSize(8);
              doc.setTextColor(150);
              doc.text("Imagen no disponible", 20, yPos + 23);
            }

            doc.setTextColor(15, 23, 42);
            doc.setFontSize(10);
            doc.setFont("helvetica", "bold");
            doc.text(`${index + 1}. ${m.cliente || "Cliente"} - ${m.fecha || ""} ${m.hora || ""}`, 62, yPos + 9);

            doc.setFontSize(8.5);
            doc.setFont("helvetica", "normal");
            doc.text(`Asesor: ${m.vendedor || "N/A"}  |  Estatus: ${m.estatus || "Pendiente"}`, 62, yPos + 15);
            doc.text(`Ubicación: ${(m.ubicacionTexto || "No registrada").slice(0, 75)}`, 62, yPos + 21);

            if (m.latitud && m.longitud) {
              doc.setTextColor(37, 99, 235);
              doc.textWithLink("Ver ubicación exacta en Google Maps", 62, yPos + 27, {
                url: `https://www.google.com/maps?q=${m.latitud},${m.longitud}`,
              });
            }

            doc.setTextColor(51, 65, 85);
            const detallesCortos = doc.splitTextToSize(`Detalles: ${m.detalles || "Sin observaciones"}`, 125);
            doc.text(detallesCortos.slice(0, 2), 62, yPos + 34);

            yPos += 52;
          });
        }
      }
    }

    const nombreArchivo = `Reporte_Minutas_SAGO_${clienteSeleccionado}_${new Date().toISOString().slice(0, 10)}.pdf`;
    doc.save(nombreArchivo);
  };

  // Exportacion alternativa en CSV (compatible con Excel)
  const generarCSV = () => {
    if (minutasFiltradas.length === 0) return;
    const headers = ["Fecha", "Hora", "Cliente", "Asesor", "Actividades", "Estatus", "Latitud", "Longitud", "Ubicación", "Detalles"];
    const lines = minutasFiltradas.map((m) =>
      [
        `"${m.fecha || ""}"`,
        `"${m.hora || ""}"`,
        `"${m.cliente || ""}"`,
        `"${m.vendedor || ""}"`,
        `"${(m.actividadesTexto || "").replace(/"/g, '""')}"`,
        `"${m.estatus || "Pendiente"}"`,
        m.latitud || 0,
        m.longitud || 0,
        `"${(m.ubicacionTexto || "").replace(/"/g, '""')}"`,
        `"${(m.detalles || "").replace(/"/g, '""')}"`,
      ].join(","),
    );
    const blob = new Blob(["\uFEFF" + [headers.join(","), ...lines].join("\n")], {
      type: "text/csv;charset=utf-8;",
    });
    const url = URL.createObjectURL(blob);
    const a = document.createElement("a");
    a.href = url;
    a.download = `Reporte_Minutas_SAGO_${new Date().toISOString().slice(0, 10)}.csv`;
    a.click();
    URL.revokeObjectURL(url);
  };

  const handleGenerar = () => {
    if (formato === "PDF") generarPDF();
    else generarCSV();
  };

  return (
    <div style={styles.overlay}>
      <div style={styles.modal}>
        {/* Barra superior */}
        <div style={styles.topBar}>
          <div>
            <h2 style={{ margin: 0, fontSize: "18px", color: "#0f172a" }}>Generación de Reportes — SAGO Minutas</h2>
            <span style={{ fontSize: "13px", color: "#64748b" }}>
              Registros listos para exportar: <strong>{minutasFiltradas.length}</strong> de {minutas.length}
            </span>
          </div>
          {onClose && (
            <button onClick={onClose} style={styles.closeBtn}>✕</button>
          )}
        </div>

        {/* Grid de 2 columnas estilo Toolbox */}
        <div style={styles.grid}>
          {/* COLUMNA IZQUIERDA: 1. Elegir Filtro */}
          <div style={styles.column}>
            <h3 style={styles.sectionTitle}>1. Elegir Filtro</h3>

            <label style={styles.label}>Rango de Fechas</label>
            <div style={{ display: "flex", gap: "10px", marginBottom: "18px" }}>
              <input type="date" value={fechaInicio} onChange={(e) => { setFechaInicio(e.target.value); setRecomendacionIA(""); }} style={styles.input} />
              <span style={{ alignSelf: "center", color: "#64748b" }}>—</span>
              <input type="date" value={fechaFin} onChange={(e) => { setFechaFin(e.target.value); setRecomendacionIA(""); }} style={styles.input} />
            </div>

            <label style={styles.label}>Cliente / Flota</label>
            <select value={clienteSeleccionado} onChange={(e) => { setClienteSeleccionado(e.target.value); setRecomendacionIA(""); }} style={styles.select}>
              {clientesUnicos.map((c) => (
                <option key={c} value={c}>{c === "TODOS" ? "Todos los clientes" : c}</option>
              ))}
            </select>

            <label style={styles.label}>Asesor Técnico / Vendedor</label>
            <select value={asesorSeleccionado} onChange={(e) => { setAsesorSeleccionado(e.target.value); setRecomendacionIA(""); }} style={styles.select}>
              {asesoresUnicos.map((a) => (
                <option key={a} value={a}>{a === "TODOS" ? "Todos los asesores" : a}</option>
              ))}
            </select>

            {/* Boton de Previsualizacion IA y Caja de Resultado */}
            {incluirIA && (
              <div style={{ marginTop: "4px" }}>
                <button type="button" onClick={handlePrevisualizarIA} disabled={analizandoIA || minutasFiltradas.length === 0} style={styles.aiPreviewBtn}>
                  {analizandoIA ? "Consultando resúmenes IA del servidor..." : "✨ Previsualizar Diagnóstico IA"}
                </button>

                {recomendacionIA && (
                  <div style={styles.aiBox}>
                    <strong style={{ color: "#1b365d", fontSize: "12px", display: "block", marginBottom: "4px" }}>
                      Diagnóstico listo para incluirse en el PDF:
                    </strong>
                    <div style={{ fontSize: "12px", color: "#334155", whiteSpace: "pre-line", lineHeight: "1.4" }}>
                      {recomendacionIA}
                    </div>
                  </div>
                )}
              </div>
            )}
          </div>

          {/* COLUMNA DERECHA: 2. Otras Opciones */}
          <div style={styles.column}>
            <h3 style={styles.sectionTitle}>2. Otras Opciones</h3>

            <label style={styles.label}>Estatus de la Minuta</label>
            <div style={styles.toggleGroup}>
              {["TODAS", "Pendiente", "Autorizado", "Rechazado"].map((est) => (
                <button
                  key={est}
                  type="button"
                  onClick={() => { setFiltroEstatus(est); setRecomendacionIA(""); }}
                  style={filtroEstatus === est ? styles.toggleActive : styles.toggleInactive}
                >
                  {est === "TODAS" ? "Todas" : est}
                </button>
              ))}
            </div>

            <label style={styles.label}>Respaldo Geográfico (GPS)</label>
            <div style={styles.toggleGroup}>
              <button type="button" onClick={() => setSoloConGPS(false)} style={!soloConGPS ? styles.toggleActive : styles.toggleInactive}>
                Todas las minutas
              </button>
              <button type="button" onClick={() => setSoloConGPS(true)} style={soloConGPS ? styles.toggleActive : styles.toggleInactive}>
                Solo con ubicación 📍
              </button>
            </div>

            <label style={styles.label}>Evidencia Fotográfica</label>
            <div style={styles.toggleGroup}>
              <button type="button" onClick={() => setIncluirFotos(true)} style={incluirFotos ? styles.toggleActive : styles.toggleInactive}>
                Incluir fotos en anexo
              </button>
              <button type="button" onClick={() => setIncluirFotos(false)} style={!incluirFotos ? styles.toggleActive : styles.toggleInactive}>
                Excluir fotos (solo tabla)
              </button>
            </div>

            <label style={styles.label}>Análisis y Recomendaciones (IA del servidor)</label>
            <div style={styles.toggleGroup}>
              <button type="button" onClick={() => setIncluirIA(true)} style={incluirIA ? styles.toggleActive : styles.toggleInactive}>
                Incluir diagnóstico IA
              </button>
              <button type="button" onClick={() => setIncluirIA(false)} style={!incluirIA ? styles.toggleActive : styles.toggleInactive}>
                Sin análisis IA
              </button>
            </div>

            <label style={styles.label}>Formato de Reporte</label>
            <div style={styles.toggleGroup}>
              <button type="button" onClick={() => setFormato("PDF")} style={formato === "PDF" ? styles.toggleActive : styles.toggleInactive}>
                PDF
              </button>
              <button type="button" onClick={() => setFormato("CSV")} style={formato === "CSV" ? styles.toggleActive : styles.toggleInactive}>
                Excel (CSV)
              </button>
            </div>

            <button type="button" onClick={handleGenerar} disabled={analizandoIA} style={styles.generateBtn}>
              {analizandoIA ? "Generando análisis IA y PDF..." : `Generar Reporte (${minutasFiltradas.length})`}
            </button>
          </div>
        </div>
      </div>
    </div>
  );
}

const styles = {
  overlay: {
    position: "fixed",
    inset: 0,
    backgroundColor: "rgba(15, 23, 42, 0.7)",
    display: "flex",
    alignItems: "center",
    justifyContent: "center",
    zIndex: 1000,
    padding: "16px",
  },
  modal: {
    backgroundColor: "#ffffff",
    borderRadius: "8px",
    width: "100%",
    maxWidth: "940px",
    maxHeight: "92vh",
    overflowY: "auto",
    padding: "24px 28px",
    boxShadow: "0 20px 25px -5px rgba(0,0,0,0.25)",
    fontFamily: "system-ui, -apple-system, sans-serif",
  },
  topBar: {
    display: "flex",
    justifyContent: "space-between",
    alignItems: "center",
    borderBottom: "1px solid #e2e8f0",
    paddingBottom: "14px",
    marginBottom: "20px",
  },
  closeBtn: {
    background: "transparent",
    border: "none",
    fontSize: "20px",
    cursor: "pointer",
    color: "#64748b",
  },
  grid: {
    display: "grid",
    gridTemplateColumns: "1fr 1fr",
    gap: "32px",
  },
  column: {
    display: "flex",
    flexDirection: "column",
  },
  sectionTitle: {
    color: "#c81e1e",
    fontSize: "18px",
    fontWeight: "600",
    marginTop: 0,
    marginBottom: "16px",
  },
  label: {
    fontSize: "12.5px",
    color: "#64748b",
    marginBottom: "6px",
    fontWeight: "500",
  },
  input: {
    flex: 1,
    padding: "8px 10px",
    border: "none",
    borderBottom: "1px solid #94a3b8",
    fontSize: "14px",
    color: "#0f172a",
    outline: "none",
  },
  select: {
    width: "100%",
    padding: "10px 6px",
    border: "none",
    borderBottom: "1px solid #94a3b8",
    fontSize: "14px",
    color: "#0f172a",
    backgroundColor: "transparent",
    marginBottom: "18px",
    outline: "none",
  },
  toggleGroup: {
    display: "flex",
    border: "1px solid #cbd5e1",
    borderRadius: "4px",
    overflow: "hidden",
    marginBottom: "14px",
  },
  toggleActive: {
    flex: 1,
    padding: "9px 8px",
    backgroundColor: "#1f2937",
    color: "#ffffff",
    border: "none",
    fontSize: "12.5px",
    fontWeight: "600",
    cursor: "pointer",
  },
  toggleInactive: {
    flex: 1,
    padding: "9px 8px",
    backgroundColor: "#ffffff",
    color: "#334155",
    border: "none",
    fontSize: "12.5px",
    cursor: "pointer",
  },
  aiPreviewBtn: {
    width: "100%",
    padding: "10px",
    backgroundColor: "#eff6ff",
    color: "#1b365d",
    border: "1px solid #93c5fd",
    borderRadius: "6px",
    fontSize: "13px",
    fontWeight: "600",
    cursor: "pointer",
  },
  aiBox: {
    marginTop: "10px",
    padding: "10px 12px",
    backgroundColor: "#f8fafc",
    borderLeft: "3px solid #1b365d",
    borderRadius: "4px",
    maxHeight: "145px",
    overflowY: "auto",
  },
  generateBtn: {
    marginTop: "8px",
    width: "100%",
    padding: "13px",
    backgroundColor: "#c81e1e",
    color: "#ffffff",
    border: "none",
    borderRadius: "4px",
    fontSize: "15px",
    fontWeight: "600",
    cursor: "pointer",
  },
};
