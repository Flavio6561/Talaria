// MapView.jsx — mappa Leaflet + OpenStreetMap.
// Props:
//   order — ordine con coordinate. Se null mostra la zona attiva.
//   role — "customer" | "rider" | "restaurant"
//   zone — { id, name, latitude, longitude } — fallback centro mappa
//   userPin — { lat, lng, label } — pin aggiuntivo (indirizzo scelto dal customer)
//   riderPos — { lat, lng } — posizione rider in tempo reale
//   profileArea — { latitude, longitude, radiusMeters, label } — posizione/raggio profilo dal /api/profile

import {useEffect, useRef} from "react";
import "./MapView.css";

const ITALY_BOUNDS = [[35.2, 6.6], [47.1, 18.8]];
const DEFAULT_CENTER = [41.9, 12.5];
const DEFAULT_ZOOM = 6;
const FOCUS_ZOOM = 14;

const toNumber = (value) => {
    const n = Number(value);
    return Number.isFinite(n) ? n : null;
};

const hasCoords = (lat, lng) => toNumber(lat) !== null && toNumber(lng) !== null;

const createEmojiIcon = (L, emoji, className = "") =>
    L.divIcon({
        className,
        html: `<div class="map-pin">${emoji}</div>`,
        iconSize: [30, 30],
        iconAnchor: [15, 30],
        popupAnchor: [0, -28],
    });

export default function MapView({order, role, zone, userPin, riderPos, profileArea}) {
    const mapRef = useRef(null);
    const instanceRef = useRef(null);
    const riderMarkerRef = useRef(null);
    const profileCircleRef = useRef(null);
    const hasFittedRef = useRef(false);

    useEffect(() => {
        hasFittedRef.current = false;
    }, [order?.id]);

    useEffect(() => {
        if (!window.L) return;
        const L = window.L;

        if (!instanceRef.current) {
            instanceRef.current = L.map(mapRef.current, {
                maxBounds: ITALY_BOUNDS,
                maxBoundsViscosity: 1.0,
                minZoom: 5,
                maxZoom: 19,
            }).setView(DEFAULT_CENTER, DEFAULT_ZOOM);

            L.tileLayer("https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png", {
                attribution: '© <a href="https://www.openstreetmap.org/">OpenStreetMap</a>',
                maxZoom: 19,
            }).addTo(instanceRef.current);
        }

        const map = instanceRef.current;

        map.eachLayer(l => {
            if (l instanceof L.Marker && l !== riderMarkerRef.current) map.removeLayer(l);
        });

        if (profileCircleRef.current) {
            map.removeLayer(profileCircleRef.current);
            profileCircleRef.current = null;
        }

        const coords = [];
        const areaRadius = toNumber(profileArea?.radiusMeters);
        const profileLat = toNumber(profileArea?.latitude);
        const profileLng = toNumber(profileArea?.longitude);
        let ownCircleCenter = null;

        if (hasCoords(zone?.latitude, zone?.longitude)) {
            const lat = toNumber(zone.latitude);
            const lng = toNumber(zone.longitude);
            const icon = createEmojiIcon(L, "📍");
            L.marker([lat, lng], {icon})
                .addTo(map)
                .bindPopup(`<strong>${zone.name ?? "City"}</strong>`);
            coords.push([lat, lng]);
        }

        if (order) {
            if (hasCoords(order.restaurantLatitude, order.restaurantLongitude)) {
                const lat = toNumber(order.restaurantLatitude);
                const lng = toNumber(order.restaurantLongitude);
                const icon = createEmojiIcon(L, "🍽️");
                L.marker([lat, lng], {icon})
                    .addTo(map)
                    .bindPopup(`<strong>${order.restaurantName ?? "Restaurant"}</strong>`);
                coords.push([lat, lng]);
                if (role === "restaurant") ownCircleCenter = [lat, lng];
            }

            if (hasCoords(order.customerLatitude, order.customerLongitude)) {
                const lat = toNumber(order.customerLatitude);
                const lng = toNumber(order.customerLongitude);
                const icon = createEmojiIcon(L, "🏠");
                L.marker([lat, lng], {icon})
                    .addTo(map)
                    .bindPopup("<strong>Delivery address</strong>");
                coords.push([lat, lng]);
                if (role === "customer") ownCircleCenter = [lat, lng];
            }

            const riderLat = toNumber(riderPos?.lat) ?? toNumber(order.riderLatitude);
            const riderLng = toNumber(riderPos?.lng) ?? toNumber(order.riderLongitude);

            if (riderLat !== null && riderLng !== null) {
                if (riderMarkerRef.current) {
                    riderMarkerRef.current.setLatLng([riderLat, riderLng]);
                } else {
                    const icon = createEmojiIcon(L, "🏍️");
                    riderMarkerRef.current = L.marker([riderLat, riderLng], {icon})
                        .addTo(map)
                        .bindPopup("<strong>Rider</strong>");
                }
                coords.push([riderLat, riderLng]);
                if (role === "rider") ownCircleCenter = [riderLat, riderLng];
            }
        } else {

            if (hasCoords(userPin?.lat, userPin?.lng)) {
                const lat = toNumber(userPin.lat);
                const lng = toNumber(userPin.lng);
                const icon = createEmojiIcon(L, "🏠");
                L.marker([lat, lng], {icon})
                    .addTo(map)
                    .bindPopup(`<strong>${userPin.label ?? "Your address"}</strong>`)
                    .openPopup();
                coords.push([lat, lng]);
                if (role === "customer") ownCircleCenter = [lat, lng];
            }

            if (hasCoords(riderPos?.lat, riderPos?.lng)) {
                const lat = toNumber(riderPos.lat);
                const lng = toNumber(riderPos.lng);
                if (riderMarkerRef.current) {
                    riderMarkerRef.current.setLatLng([lat, lng]);
                } else {
                    const icon = createEmojiIcon(L, "🏍️");
                    riderMarkerRef.current = L.marker([lat, lng], {icon})
                        .addTo(map)
                        .bindPopup("<strong>Your position</strong>")
                        .openPopup();
                }
                coords.push([lat, lng]);
                if (role === "rider") ownCircleCenter = [lat, lng];
            }

            if (role === "restaurant" && profileLat !== null && profileLng !== null) {
                const icon = createEmojiIcon(L, "🍽️");
                L.marker([profileLat, profileLng], {icon})
                    .addTo(map)
                    .bindPopup("<strong>Your restaurant</strong>");
                coords.push([profileLat, profileLng]);
                ownCircleCenter = [profileLat, profileLng];
            }

            if (role === "customer" && !hasCoords(userPin?.lat, userPin?.lng) && profileLat !== null && profileLng !== null) {
                const icon = createEmojiIcon(L, "🏠");
                L.marker([profileLat, profileLng], {icon})
                    .addTo(map)
                    .bindPopup(`<strong>${profileArea?.label ?? "Your address"}</strong>`);
                coords.push([profileLat, profileLng]);
                ownCircleCenter = [profileLat, profileLng];
            }
        }

        // Fallback to profile coordinates if role-specific marker is unavailable.
        if (!ownCircleCenter && profileLat !== null && profileLng !== null) {
            ownCircleCenter = [profileLat, profileLng];
            coords.push([profileLat, profileLng]);
        }

        if (ownCircleCenter && areaRadius !== null && areaRadius > 0) {
            profileCircleRef.current = L.circle(ownCircleCenter, {
                radius: areaRadius,
                color: "#4a90d9",
                fillColor: "#4a90d9",
                fillOpacity: 0.08,
                weight: 1.5,
                dashArray: "6 4",
            }).addTo(map);
        }

        if (!hasFittedRef.current) {
            if (coords.length >= 2) {
                map.fitBounds(coords, {padding: [50, 50], animate: false});
            } else if (coords.length === 1) {
                map.setView(coords[0], FOCUS_ZOOM, {animate: false});
            } else {
                map.fitBounds(ITALY_BOUNDS, {animate: false});
            }
            hasFittedRef.current = true;
        }

    }, [order, zone, userPin, riderPos, profileArea?.latitude, profileArea?.longitude, profileArea?.radiusMeters, profileArea?.label, role]);

    useEffect(() => {
        if (!window.L || !instanceRef.current) return;
        const lat = toNumber(riderPos?.lat);
        const lng = toNumber(riderPos?.lng);
        if (lat === null || lng === null) return;

        const L = window.L;
        const map = instanceRef.current;

        if (riderMarkerRef.current) {
            riderMarkerRef.current.setLatLng([lat, lng]);
        } else if (!order) {
            const icon = createEmojiIcon(L, "🏍️");
            riderMarkerRef.current = L.marker([lat, lng], {icon})
                .addTo(map)
                .bindPopup("<strong>Your position</strong>");
        }
    }, [riderPos]);

    return (
        <div className="map-wrapper">
            <div ref={mapRef} className="map-container"/>
            <div className="map-legend">
                <span>🍽️ Restaurant</span>
                <span>🏠 Delivery / Address</span>
                <span>🏍️ Rider</span>
                <span>📍 Zone</span>
            </div>
        </div>
    );
}