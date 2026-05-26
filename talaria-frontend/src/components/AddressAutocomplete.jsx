// AddressAutocomplete.jsx
// Autocomplete per città e indirizzi italiani via Nominatim.
// Il dropdown è un portale nel <body> via position:fixed — non viene mai
// tagliato da overflow, clip-path o qualsiasi altro contesto del genitore.
//
// Props:
//   label — testo label
//   value — valore controllato
//   onChange   — callback(string) ad ogni keystroke / selezione
//   onSelect — callback(nominatimItem) quando si sceglie un suggerimento (ha lat/lon)
//   placeholder
//   cityOnly — true: cerca solo comuni; false: cerca indirizzi completi
//   cityValue — (solo address) comune già scelto: filtra risultati e blocca il campo se vuoto

import {useEffect, useRef, useState} from "react";
import {createPortal} from "react-dom";
import "./AddressAutocomplete.css";

async function nominatimSearch(query) {
    if (!query || query.length < 2) return [];
    const params = new URLSearchParams({
        q: query,
        countrycodes: "it",
        format: "json",
        addressdetails: "1",
        limit: "7",
        email: "talaria-app@example.com",
    });
    try {
        const res = await fetch(
            `https://nominatim.openstreetmap.org/search?${params}`,
            {headers: {"Accept-Language": "it,en;q=0.9"}}
        );
        if (!res.ok) return [];
        return await res.json();
    } catch {
        return [];
    }
}

export default function AddressAutocomplete({
                                                value, onChange, onSelect,
                                                placeholder, label,
                                                cityOnly = false,
                                                cityValue = "",
                                            }) {
    const [suggestions, setSuggestions] = useState([]);
    const [open, setOpen] = useState(false);
    const [loading, setLoading] = useState(false);
    const [dropPos, setDropPos] = useState({top: 0, left: 0, width: 0});

    const inputRef = useRef(null);
    const timerRef = useRef(null);
    const skipRef = useRef(false);

    const isLocked = !cityOnly && !cityValue;

    // Ricalcola posizione del dropdown in base all'input
    const updatePos = () => {
        if (!inputRef.current) return;
        const r = inputRef.current.getBoundingClientRect();
        setDropPos({top: r.bottom + window.scrollY + 4, left: r.left + window.scrollX, width: r.width});
    };

    useEffect(() => {
        if (!open) return;
        const h = () => updatePos();
        window.addEventListener("scroll", h, true);
        window.addEventListener("resize", h);
        return () => {
            window.removeEventListener("scroll", h, true);
            window.removeEventListener("resize", h);
        };
    }, [open]);

    const doFetch = async (raw) => {
        if (!raw || raw.length < 2) {
            setSuggestions([]);
            setOpen(false);
            return;
        }
        setLoading(true);
        try {
            let query;
            if (cityOnly) {
                // Cerca comuni/province italiane
                query = `${raw}, Italia`;
            } else {
                // Cerca indirizzi nel comune scelto
                query = cityValue ? `${raw}, ${cityValue}, Italia` : `${raw}, Italia`;
            }
            const results = await nominatimSearch(query);
            setSuggestions(results);
            if (results.length > 0) {
                updatePos();
                setOpen(true);
            } else setOpen(false);
        } catch {
            setSuggestions([]);
            setOpen(false);
        } finally {
            setLoading(false);
        }
    };

    const handleChange = (e) => {
        if (isLocked) return;
        const v = e.target.value;
        onChange(v);
        if (skipRef.current) {
            skipRef.current = false;
            return;
        }
        clearTimeout(timerRef.current);
        timerRef.current = setTimeout(() => doFetch(v), 350);
    };

    const handleSelect = (item) => {
        let selected;
        if (cityOnly) {
            selected =
                item.address?.city ||
                item.address?.town ||
                item.address?.village ||
                item.address?.county ||
                item.display_name.split(",")[0].trim();
        } else {
            const a = item.address ?? {};
            const street = [a.road, a.house_number].filter(Boolean).join(" ");
            const city = a.city || a.town || a.village || "";
            selected = [street, city].filter(Boolean).join(", ") || item.display_name;
        }
        skipRef.current = true;
        onChange(selected);
        if (onSelect) onSelect(item);
        setSuggestions([]);
        setOpen(false);
    };

    const getDisplayLabel = (s) => {
        if (cityOnly) {
            return s.address?.city || s.address?.town || s.address?.village || s.display_name.split(",")[0].trim();
        }
        return s.display_name;
    };

    // Dropdown renderizzato come portale direttamente nel <body>
    // → non è mai dentro un contesto con overflow/clip/transform
    const dropdown = open && suggestions.length > 0 && createPortal(
        <ul
            className="autocomplete-list"
            style={{position: "absolute", top: dropPos.top, left: dropPos.left, width: dropPos.width}}
            onMouseDown={e => e.preventDefault()} // impedisce blur prima del click
        >
            {suggestions.map((s, i) => (
                <li key={i} className="autocomplete-item" onClick={() => handleSelect(s)}>
                    {getDisplayLabel(s)}
                </li>
            ))}
        </ul>,
        document.body
    );

    return (
        <div className="autocomplete-wrap">
            {label && <label className="autocomplete-label">{label}</label>}
            <input
                ref={inputRef}
                type="text"
                className={`autocomplete-input${isLocked ? " autocomplete-input--locked" : ""}`}
                value={value}
                onChange={handleChange}
                onFocus={() => {
                    if (!isLocked) updatePos();
                }}
                onBlur={() => setTimeout(() => setOpen(false), 150)}
                placeholder={isLocked ? "Enter city first" : placeholder}
                autoComplete="off"
                disabled={isLocked}
            />
            {loading && !isLocked && (
                <div className="autocomplete-loading">Searching…</div>
            )}
            {dropdown}
        </div>
    );
}