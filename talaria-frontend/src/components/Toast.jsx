// Toast.jsx — global notification popup (success, error, info, warning).
// Used instead of inline msg strings — stays visible even when the cart disappears.
// Usage: import { useToast } from './Toast'; then const toast = useToast(); toast.success('Done!');

import {createContext, useCallback, useContext, useState} from "react";
import "./Toast.css";

const ToastContext = createContext(null);

let idCounter = 0;

export function ToastProvider({children}) {
    const [toasts, setToasts] = useState([]);

    const show = useCallback((message, type = "info", duration = 4000) => {
        const id = ++idCounter;
        setToasts(prev => [...prev, {id, message, type}]);
        setTimeout(() => setToasts(prev => prev.filter(t => t.id !== id)), duration);
    }, []);

    const remove = useCallback((id) => {
        setToasts(prev => prev.filter(t => t.id !== id));
    }, []);

    const toast = {
        success: (msg, dur) => show(msg, "success", dur),
        error: (msg, dur) => show(msg, "error", dur),
        warning: (msg, dur) => show(msg, "warning", dur),
    };

    return (
        <ToastContext.Provider value={toast}>
            {children}
            <div className="toast-container">
                {toasts.map(t => (
                    <div key={t.id} className={`toast toast--${t.type}`} onClick={() => remove(t.id)}>
            <span className="toast-icon">
              {t.type === "success" ? "✓" : t.type === "error" ? "✕" : t.type === "warning" ? "⚠" : "ℹ"}
            </span>
                        <span className="toast-msg">{t.message}</span>
                    </div>
                ))}
            </div>
        </ToastContext.Provider>
    );
}

export const useToast = () => useContext(ToastContext);