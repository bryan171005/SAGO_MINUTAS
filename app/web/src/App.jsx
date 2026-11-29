import React, { useState } from 'react';
import { db } from './firebase';
import { collection, query, where, getDocs } from 'firebase/firestore';
import logoSago from './logosago.png';
import Dashboard from './Dashboard';

function App() {
  const [usuarioActivo, setUsuarioActivo] = useState(() => {
    const guardado = localStorage.getItem('sago_admin');
    return guardado ? JSON.parse(guardado) : null;
  });

  const [nombre, setNombre] = useState('');
  const [contrasena, setContrasena] = useState('');
  const [mostrarPassword, setMostrarPassword] = useState(false);
  const [error, setError] = useState('');
  const [cargando, setCargando] = useState(false);

  const manejarLogin = async (e) => {
    e.preventDefault();
    setError('');

    if (!nombre.trim() || !contrasena.trim()) {
      setError('Ingresa tu usuario y contraseña.');
      return;
    }

    setCargando(true);
    try {
      const q = query(
        collection(db, 'usuarios'),
        where('nombre', '==', nombre.trim()),
        where('contrasena', '==', contrasena.trim())
      );

      const snapshot = await getDocs(q);

      if (snapshot.empty) {
        setError('Usuario o contraseña incorrectos.');
        setCargando(false);
        return;
      }

      const datosUsuario = snapshot.docs[0].data();

      if (datosUsuario.rol !== 'Gerente') {
        setError('Acceso denegado: solo usuarios con rol Gerente pueden entrar al panel.');
        setCargando(false);
        return;
      }

      const sesion = {
        id: snapshot.docs[0].id,
        nombre: datosUsuario.nombre,
        rol: datosUsuario.rol
      };

      localStorage.setItem('sago_admin', JSON.stringify(sesion));
      setUsuarioActivo(sesion);
    } catch (err) {
      console.error('Error al iniciar sesión:', err);
      setError('Error de conexión con Firestore. Revisa tus reglas de seguridad.');
    } finally {
      setCargando(false);
    }
  };

  const cerrarSesion = () => {
    localStorage.removeItem('sago_admin');
    setUsuarioActivo(null);
    setNombre('');
    setContrasena('');
  };

  if (usuarioActivo) {
    return <Dashboard alSalir={cerrarSesion} usuario={usuarioActivo} />;
  }

  return (
    <div className="sago-container">
      <div className="sago-card">
        <div className="logo-container">
          <div className="logo-glow"></div>
          <img src={logoSago} alt="Logo SAGO" className="sago-logo" />
        </div>

        <h1 className="sago-title">SAGO</h1>
        <p className="sago-subtitle">Acceso Administrativo — Panel Gerencial</p>

        <form onSubmit={manejarLogin} style={{ width: '100%', marginTop: '20px', textAlign: 'left' }}>
          <div style={{ marginBottom: '14px' }}>
            <label style={{ display: 'block', color: '#888e93', fontSize: '0.85rem', marginBottom: '5px' }}>
              Usuario (Nombre registrado):
            </label>
            <input
              type="text"
              placeholder="Ej. Bryan Hernandez"
              value={nombre}
              onChange={(e) => setNombre(e.target.value)}
              style={inputStyle}
            />
          </div>

          <div style={{ marginBottom: '18px' }}>
            <label style={{ display: 'block', color: '#888e93', fontSize: '0.85rem', marginBottom: '5px' }}>
              Contraseña:
            </label>
            <div style={{ position: 'relative', display: 'flex', alignItems: 'center' }}>
              <input
                type={mostrarPassword ? 'text' : 'password'}
                placeholder="••••••••"
                value={contrasena}
                onChange={(e) => setContrasena(e.target.value)}
                style={{ ...inputStyle, paddingRight: '42px' }}
              />
              <button
                type="button"
                onClick={() => setMostrarPassword(!mostrarPassword)}
                title={mostrarPassword ? 'Ocultar contraseña' : 'Ver contraseña'}
                style={eyeButtonStyle}
              >
                {mostrarPassword ? (
                  /* Icono Ojo Tachado (Ocultar) */
                  <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                    <path d="M17.94 17.94A10.07 10.07 0 0 1 12 20c-7 0-11-8-11-8a18.45 18.45 0 0 1 5.06-5.94M9.9 4.24A9.12 9.12 0 0 1 12 4c7 0 11 8 11 8a18.5 18.5 0 0 1-2.16 3.19m-6.72-1.07a3 3 0 1 1-4.24-4.24" />
                    <line x1="1" y1="1" x2="23" y2="23" />
                  </svg>
                ) : (
                  /* Icono Ojo Abierto (Mostrar) */
                  <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                    <path d="M1 12s4-8 11-8 11 8 11 8-4 8-11 8-11-8-11-8z" />
                    <circle cx="12" cy="12" r="3" />
                  </svg>
                )}
              </button>
            </div>
          </div>

          {error && (
            <p style={{ color: '#E21C24', fontSize: '0.85rem', marginBottom: '14px', textAlign: 'center', fontWeight: '500' }}>
              {error}
            </p>
          )}

          <button type="submit" className="sago-button" disabled={cargando} style={{ width: '100%' }}>
            {cargando ? 'Verificando...' : 'Entrar al Sistema'}
          </button>
        </form>
      </div>
    </div>
  );
}

const inputStyle = {
  width: '100%',
  padding: '11px 12px',
  borderRadius: '6px',
  border: '1px solid rgba(255,255,255,0.12)',
  backgroundColor: '#111315',
  color: '#ffffff',
  fontSize: '0.95rem',
  boxSizing: 'border-box',
  outline: 'none'
};

const eyeButtonStyle = {
  position: 'absolute',
  right: '10px',
  background: 'transparent',
  border: 'none',
  color: '#888e93',
  cursor: 'pointer',
  display: 'flex',
  alignItems: 'center',
  justifyContent: 'center',
  padding: '4px'
};

export default App;