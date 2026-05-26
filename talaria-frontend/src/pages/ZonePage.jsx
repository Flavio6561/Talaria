// ZonePage.jsx — selezione zona (solo customer).
// Click su zona → popup con autocomplete indirizzo + mappa con pin.
// Se l'indirizzo non ha numero civico, aggiunge "1" per il geocoding.

import {useEffect, useRef, useState} from "react";
import {useNavigate} from "react-router-dom";
import {useAuth} from "../context/AuthContext";
import {getZones, parseError, updateCustomerPosition} from "../api/api";
import {useToast} from "../components/Toast";
import AddressAutocomplete from "../components/AddressAutocomplete";
import "./ZonePage.css";

// Mini-mappa Leaflet con un singolo pin
function MiniMap({lat, lng, label}) {
    const divRef = useRef(null);
    const mapRef = useRef(null);
    const markerRef = useRef(null);

    useEffect(() => {
        if (!window.L || !divRef.current) return;
        const L = window.L;
        if (!mapRef.current) {
            mapRef.current = L.map(divRef.current, {
                zoomControl: true,
                scrollWheelZoom: false,
                attributionControl: true,
            }).setView([lat, lng], 16);
            L.tileLayer("https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png", {
                attribution: '© <a href="https://www.openstreetmap.org/">OpenStreetMap</a>',
                maxZoom: 19,
            }).addTo(mapRef.current);
        }
        // Aggiorna / sposta pin
        if (markerRef.current) mapRef.current.removeLayer(markerRef.current);
        const icon = L.divIcon({
            className: "",
            html: '<div style="font-size:28px;line-height:1;filter:drop-shadow(0 2px 4px rgba(0,0,0,.4))">📍</div>',
            iconAnchor: [14, 28],
        });
        markerRef.current = L.marker([lat, lng], {icon})
            .addTo(mapRef.current)
            .bindPopup(`<strong>${label}</strong>`)
            .openPopup();
        mapRef.current.setView([lat, lng], 16);
    }, [lat, lng, label]);

    // Cleanup alla chiusura popup
    useEffect(() => () => {
        if (mapRef.current) {
            mapRef.current.remove();
            mapRef.current = null;
        }
    }, []);

    return (
        <div
            ref={divRef}
            style={{
                height: 200,
                marginTop: "1rem",
                borderRadius: "var(--radius)",
                border: "1.5px solid var(--secondary-dark)",
                overflow: "hidden",
                zIndex: 0,
            }}
        />
    );
}

export default function ZonePage() {
    const navigate = useNavigate();
    const {user} = useAuth();

    const [zones, setZones] = useState([]);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState("");
    const toast = useToast();

    const [popup, setPopup] = useState(null);   // zone object
    const [address, setAddress] = useState("");
    const [pin, setPin] = useState(null);   // { lat, lng, label }
    const [addrErr, setAddrErr] = useState("");

    useEffect(() => {
        getZones()
            .then(r => setZones(r.data))
            .catch(() => setError("Unable to load cities. Is the server running?"))
            .finally(() => setLoading(false));
    }, []);

    const openPopup = (zone) => {
        setPopup(zone);
        setAddress("");
        setPin(null);
        setAddrErr("");
    };
    const closePopup = () => {
        setPopup(null);
        setAddress("");
        setPin(null);
        setAddrErr("");
    };

    // Quando Nominatim restituisce un risultato: salva lat/lng
    // Se non c'è house_number, aggiunge "1" per avere coordinate precise
    const handleAddressSelect = (item) => {
        const lat = parseFloat(item.lat);
        const lng = parseFloat(item.lon);
        if (!isNaN(lat) && !isNaN(lng)) {
            // Costruisce label leggibile
            const a = item.address ?? {};
            const hasNumber = !!a.house_number;
            const street = [a.road, hasNumber ? a.house_number : "1"].filter(Boolean).join(" ");
            const city = a.city || a.town || a.village || "";
            const label = [street, city].filter(Boolean).join(", ") || item.display_name;
            setPin({lat, lng, label});
            setAddrErr("");
        }
    };

    const handleConfirm = async () => {
        if (!address.trim()) {
            setAddrErr("Please type an address");
            return;
        }
        if (!pin) {
            setAddrErr("Choose an address from the dropdown to verify it exists");
            return;
        }

        try {
            await updateCustomerPosition(popup.name, pin.label, pin.lat, pin.lng);
        } catch (e) {
            toast.error(parseError(e));
            setAddrErr("Failed to update position");
            return;
        }

        localStorage.setItem("zoneName", popup.name);
        localStorage.setItem("zona", popup.name);
        localStorage.setItem("userPin", JSON.stringify({lat: pin.lat, lng: pin.lng, label: pin.label}));

        navigate(
            user?.role === "rider"
                ? "/rider"
                : user?.role === "restaurant"
                    ? "/restaurant"
                    : "/customer"
        );
    };

    return (
        <div className="zone-page">
            <div className="zone-header fade-in">
                <button
                    className="btn-back"
                    onClick={() =>
                        navigate(
                            user?.role === "rider"
                                ? "/rider"
                                : user?.role === "restaurant"
                                    ? "/restaurant"
                                    : "/customer"
                        )
                    }
                >
                    ← Back to dashboard
                </button>
                <h1>Change city</h1>
                <p>Choose a different city to see restaurants and orders in that area</p>
            </div>

            {loading && <p className="zone-loading fade-in">Loading cities…</p>}
            {error && <p className="zone-error   fade-in">{error}</p>}

            <div className="zone-grid stagger">
                {zones.map(z => (
                    <button key={z.id} className="zone-card fade-in" onClick={() => openPopup(z)}>
                        <span className="zone-icon">📍</span>
                        <span className="zone-name">{z.name}</span>
                        <span className="zone-id">{z.id}</span>
                    </button>
                ))}
            </div>

            {popup && (
                <div className="zone-overlay" onClick={closePopup}>
                    <div className="zone-popup scale-in" onClick={e => e.stopPropagation()}>

                        <div className="zone-popup-header">
                            <h2>📍 {popup.name}</h2>
                            <button className="zone-popup-close" onClick={closePopup}>✕</button>
                        </div>

                        <p className="zone-popup-sub">
                            Enter an address in <strong>{popup.name}</strong> to confirm this city.
                        </p>

                        <AddressAutocomplete
                            label="Address"
                            value={address}
                            onChange={val => {
                                setAddress(val);
                                setPin(null);
                                setAddrErr("");
                            }}
                            onSelect={handleAddressSelect}
                            placeholder={`e.g. Via Roma, ${popup.name}`}
                            cityOnly={false}
                            cityValue={popup.name}
                        />

                        {addrErr && <p className="zone-addr-err">{addrErr}</p>}

                        {pin && (
                            <>
                                <p className="zone-pin-ok">✓ {pin.label}</p>
                                <MiniMap lat={pin.lat} lng={pin.lng} label={pin.label}/>
                            </>
                        )}

                        <div className="zone-popup-actions">
                            <button className="btn-primary" onClick={handleConfirm}>Confirm</button>
                            <button className="btn-outline" onClick={closePopup}>Cancel</button>
                        </div>
                    </div>
                </div>
            )}
        </div>
    );
}