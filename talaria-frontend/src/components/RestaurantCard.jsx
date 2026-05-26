// RestaurantCard.jsx — card con effetto flip 3D per i ristoranti.
// Fronte: nome, indirizzo, icona.
// Retro: dettagli completi + bottone "Vedi menu →" per aprire il menu del ristorante.
//
// Props:
//   restaurant (r) — oggetto ristorante { id, name, address, zoneName }
//   onSelect — callback chiamata quando l'utente clicca "Vedi menu →"
//                    Viene passata l'oggetto ristorante intero per poi caricare il menu

import {useState} from "react"; // per lo stato del flip (aperta/chiusa)
import "./RestaurantCard.css";

export default function RestaurantCard({restaurant: r, onSelect}) {
    // flipped: true = mostra il retro, false = mostra il fronte
    const [flipped, setFlipped] = useState(false);
    const phoneHref = r?.phone ? `tel:${String(r.phone).replace(/\s+/g, "")}` : null;

    return (
        // Il click sul contenitore toglie/attiva il flip
        // La classe "flipped" attiva le trasformazioni CSS che ruotano la card
        <div
            className={`rcard ${flipped ? "flipped" : ""}`}
            onClick={() => setFlipped(f => !f)} // toggle: se era aperta la chiude, e viceversa
        >

            {/* ── FRONTE: vista compatta ── */}
            <div className="rcard-front">
                <span className="rcard-icon">🍽️</span>
                <p className="rcard-name">
                    {r.name}
                    {r.open === false && (
                        <span style={{
                            position: "absolute",
                            top: "10px",
                            right: "10px",
                            background: "rgba(220, 53, 69, 0.1)",
                            color: "#dc3545",
                            padding: "2px 8px",
                            borderRadius: "10px",
                            fontSize: "0.65rem",
                            fontWeight: "bold",
                            border: "1px solid #dc3545"
                        }}>
                            CLOSED
                        </span>
                    )}
                </p>

                <p className="rcard-address">📍 {r.address}</p>

                {r.open === false && r.openingTime && (
                    <p style={{fontSize: "0.75rem", color: "var(--accent)"}}>
                        Opens at {r.openingTime.slice(0, 5)}
                    </p>
                )}

                <span className="rcard-hint">Click for details</span> {/* suggerimento interazione */}
            </div>

            {/* ── RETRO: vista dettagliata + CTA ── */}
            <div className="rcard-back">
                <p className="rcard-name">{r.name}</p>

                {/* Lista dettagli: indirizzo, città, telefono (opzionale) */}
                <div className="rcard-details">
                    <p>📍 {r.address}</p>
                    <p>🏙️ {r.zoneName}</p>
                </div>

                {/* Bottone principale: chiama onSelect passando l'oggetto ristorante.
            e.stopPropagation(): evita che il click propaghi al div padre e attivi il flip */}
                <button
                    className="btn-primary rcard-btn"
                    onClick={(e) => {
                        e.stopPropagation();
                        onSelect(r);
                    }}
                >
                    See menu →
                </button>
                {phoneHref && (
                    <button
                        className="btn-outline rcard-btn rcard-btn--secondary"
                        onClick={(e) => {
                            e.stopPropagation();
                            open(phoneHref);
                        }}
                    >
                        📞 Call
                    </button>
                )}
            </div>
        </div>
    );
}