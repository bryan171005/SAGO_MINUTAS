import { initializeApp } from "firebase/app";
import { getAuth, GoogleAuthProvider } from "firebase/auth";
import { getFirestore } from "firebase/firestore"; // TODO(WP29): eliminar uso Firestore directo del dashboard

const firebaseConfig = {
  apiKey: import.meta.env.VITE_FIREBASE_API_KEY || "AIzaSyCZ7qUD9g6p76M2gUD72J8QH3jXtzTX7ag",
  authDomain: import.meta.env.VITE_FIREBASE_AUTH_DOMAIN || "sago-minutas.firebaseapp.com",
  projectId: import.meta.env.VITE_FIREBASE_PROJECT_ID || "sago-minutas",
  storageBucket: import.meta.env.VITE_FIREBASE_STORAGE_BUCKET || "sago-minutas.firebasestorage.app",
  messagingSenderId: import.meta.env.VITE_FIREBASE_MESSAGING_SENDER_ID || "672807690917",
  appId: import.meta.env.VITE_FIREBASE_APP_ID || "1:672807690917:web:4ee039ec357716428c234c",
  measurementId: import.meta.env.VITE_FIREBASE_MEASUREMENT_ID || "G-GG2MWKG297",
};

const app = initializeApp(firebaseConfig);

export const auth = getAuth(app);
export const googleProvider = new GoogleAuthProvider();
googleProvider.setCustomParameters({ prompt: "select_account" });

// TODO(WP29): quitar Firestore del web; los datos de negocio deben venir de la API.
export const db = getFirestore(app);
