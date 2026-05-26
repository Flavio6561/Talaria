// PageLoader.jsx — overlay di caricamento fullscreen.
// Si mostra automaticamente durante le chiamate API e si nasconde quando finiscono.
// Non va chiamato manualmente: legge lo stato da LoadingContext.
//
// Per attivarlo da una pagina:
//   const { startLoading, stopLoading } = useLoading();
//   startLoading();
//   fetch(...).finally(stopLoading);

import {useLoading} from "../context/LoadingContext"; // legge lo stato loading (true/false)
import "./PageLoader.css";

// Tenta di caricare il logo per mostrarlo durante il caricamento.
// Stesso pattern di Navbar.jsx: fallback al simbolo ✦ se il file non esiste.
let logoSrc;
try {
    logoSrc = new URL("../assets/talaria-logo.png", import.meta.url).href;
} catch {
    logoSrc = null;
}

export default function PageLoader() {
    const {loading} = useLoading(); // true se almeno una chiamata API è in corso

    // Se non c'è niente in caricamento, non renderizza nulla (nessun DOM, nessun costo)
    if (!loading) return null;

    return (
        // Overlay: copre tutto lo schermo con sfondo semitrasparente e blur
        <div className="page-loader">
            <div className="page-loader__content">

                {/* Logo animato: pulsa lentamente per indicare attività */}
                {logoSrc
                    ? <img src={logoSrc} alt="Talaria" className="page-loader__logo"/>
                    : <span className="page-loader__fallback">✦</span> // fallback se logo non trovato
                }

                {/* Barra di progresso animata: scorre da sinistra a destra in loop */}
                <div className="page-loader__bar">
                    <div className="page-loader__bar-fill"/>
                    {/* la parte colorata che scorre */}
                </div>

                {/* Testo descrittivo sotto la barra */}
                <p className="page-loader__text">Loading...</p>
            </div>
        </div>
    );
}