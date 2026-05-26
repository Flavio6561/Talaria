// LoadingContext.jsx — gestione globale del loader di pagina.
// Espone: loading (boolean), startLoading(), stopLoading().
//
// Come funziona:
//   Ogni volta che una pagina fa una chiamata API chiama startLoading() prima
//   e stopLoading() nel .finally(). Il PageLoader legge "loading" e si mostra/nasconde.
//
// Gestione chiamate parallele:
//   Un counter interno conta quante chiamate API sono ancora in corso.
//   Il loader sparisce SOLO quando tutte le chiamate sono finite (counter == 0).
//   Es: se partono 2 fetch in parallelo, il loader resta finché entrambe non finiscono.

import {createContext, useCallback, useContext, useRef, useState} from "react";
// createContext/useContext: sistema di contesto React
// useState: stato booleano del loader
// useCallback: memorizza le funzioni per evitare re-render inutili
// useRef: counter mutabile che NON causa re-render quando cambia

// Crea il contesto con valore di default null
const LoadingContext = createContext(null);

// ─────────────────────────────────────────────────────────────
// LoadingProvider — wrappa tutta l'app in App.jsx.
// ─────────────────────────────────────────────────────────────
export function LoadingProvider({children}) {
    const [loading, setLoading] = useState(false); // true = mostra overlay, false = nasconde

    // counter: numero di chiamate API attualmente in corso.
    // useRef perché non deve causare re-render quando cambia (è solo un contatore interno).
    const counter = useRef(0);

    // startLoading — chiamare PRIMA di ogni fetch API.
    // useCallback: la funzione viene ricreata solo se cambiano le dipendenze ([] = mai).
    const startLoading = useCallback(() => {
        counter.current += 1; // una chiamata in più è partita
        setLoading(true);     // mostra il loader
    }, []);

    // stopLoading — chiamare nel .finally() di ogni fetch API.
    const stopLoading = useCallback(() => {
        // Math.max(0, ...) evita che il counter vada sotto zero (bug difensivo)
        counter.current = Math.max(0, counter.current - 1);
        // Nasconde il loader SOLO quando tutte le chiamate sono terminate
        if (counter.current === 0) setLoading(false);
    }, []);

    return (
        // Rende loading, startLoading, stopLoading disponibili ovunque nell'app
        <LoadingContext.Provider value={{loading, startLoading, stopLoading}}>
            {children}
        </LoadingContext.Provider>
    );
}

// useLoading — hook per usare il loading context.
// Uso tipico nelle pagine:
//   const { startLoading, stopLoading } = useLoading();
//   startLoading();
//   fetch(...).finally(stopLoading);
export const useLoading = () => useContext(LoadingContext);
