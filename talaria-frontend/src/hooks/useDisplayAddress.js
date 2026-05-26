// useDisplayAddress.js
// Restituisce l'indirizzo da mostrare nell'header della dashboard.
//
// Priorità:
//   1. userPin.label — indirizzo scelto nella ZonePage (solo customer)
//   2. user.address — indirizzo registrato, letto da /api/profile al login
//   3. localStorage("address") — fallback se il context non è ancora aggiornato
//
// Il Nominatim fallback è stato rimosso: /api/profile restituisce sempre address.

import {useEffect, useState} from "react";

export function useDisplayAddress({userPin, userAddress, zoneName}) {
    const [address, setAddress] = useState(() => {
        // Init sincrona: usa subito ciò che è già nel localStorage
        if (userPin?.label) return userPin.label;
        if (userAddress) return userAddress;
        return localStorage.getItem("address") ?? null;
    });

    useEffect(() => {
        if (userPin?.label) {
            setAddress(userPin.label);
            return;
        }
        if (userAddress) {
            setAddress(userAddress);
            return;
        }
        // Ultimo tentativo: rileggi il localStorage (utile se AuthContext aggiorna dopo il render)
        const saved = localStorage.getItem("address");
        if (saved) setAddress(saved);
    }, [userPin?.label, userAddress, zoneName]);

    return address;
}
