import {useEffect, useMemo, useRef, useState} from "react";
import {useNavigate} from "react-router-dom";
import {
    applyForOrder,
    getAvailableOrders,
    getMyOrders,
    getZones,
    markDelivered,
    markPickedUp,
    parseError,
    updateRiderPosition,
} from "../api/api";
import {useLoading} from "../context/LoadingContext";
import {useAuth} from "../context/AuthContext";
import {useToast} from "../components/Toast";
import StatusBadge from "../components/StatusBadge";
import MapView from "../components/MapView";
import "./Dashboard.css";

const RIDER_SPEED_KMH = 20;

function distKm(lat1, lng1, lat2, lng2) {
    const R = 6371;
    const dLat = ((lat2 - lat1) * Math.PI) / 180;
    const dLng = ((lng2 - lng1) * Math.PI) / 180;
    const a =
        Math.sin(dLat / 2) ** 2 +
        Math.cos((lat1 * Math.PI) / 180) *
        Math.cos((lat2 * Math.PI) / 180) *
        Math.sin(dLng / 2) ** 2;
    return R * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
}

function etaMin(km) {
    return Math.round((km / RIDER_SPEED_KMH) * 60);
}

function formatEtaMinutes(minutes) {
    if (minutes == null || Number.isNaN(minutes)) return null;
    if (minutes <= 0) return "< 1 minute";
    return `~${minutes} min`;
}

function isLocationAccessError(error) {
    const code = Number(error?.code);
    return code === 1 || code === 2;
}

function getPhoneHref(phone) {
    if (!phone) return null;
    const normalized = String(phone).replace(/\s+/g, "");
    return normalized ? `tel:${normalized}` : null;
}

function askOrderCode(actionLabel, toast) {
    const rawCode = window.prompt(`Enter the 6-digit ${actionLabel} code`);
    if (rawCode === null) return null;

    const normalizedCode = rawCode.trim();
    if (!/^\d{6}$/.test(normalizedCode)) {
        toast.error("Code must be exactly 6 digits");
        return null;
    }

    return Number.parseInt(normalizedCode, 10);
}

export default function RiderDashboard() {
    const zoneName = localStorage.getItem("zoneName") ?? "";
    const username = localStorage.getItem("username") ?? "Rider";
    const sessionRiderId = Number.parseInt(localStorage.getItem("id") ?? "", 10);
    const totalEarned = parseFloat(localStorage.getItem("balance"));
    const {startLoading, stopLoading} = useLoading();
    const {user, refreshBalance} = useAuth();
    const navigate = useNavigate();
    const toast = useToast();

    const [tab, setTab] = useState("available");
    const [orders, setOrders] = useState([]);
    const [myOrders, setMyOrders] = useState([]);
    const [submitting, setSubmitting] = useState(false);
    const [mapOrder, setMapOrder] = useState(null);
    const [gpsStatus, setGpsStatus] = useState("idle");
    const [locationRequired, setLocationRequired] = useState(false);
    const [activeZone, setActiveZone] = useState(null);
    const [riderPos, setRiderPos] = useState(null);
    const [eta, setEta] = useState(null);
    const notifiedSelectedOrdersRef = useRef(new Set());
    const profileArea = useMemo(() => ({
        latitude: user?.latitude ?? null,
        longitude: user?.longitude ?? null,
        radiusMeters: user?.radiusMeters ?? null,
        label: "Rider profile position",
    }), [user?.latitude, user?.longitude, user?.radiusMeters]);

    const deliveredCount = myOrders.filter((o) => o.status === "DELIVERED").length;
    const activeCount = myOrders.filter((o) =>
        ["PREPARING", "PICKED_UP"].includes(o.status)
    ).length;

    useEffect(() => {
        getZones()
            .then((res) => {
                const match = res.data.find((z) => z.id === zoneName || z.name === zoneName);
                if (match) setActiveZone(match);
            })
            .catch(() => {
            });
    }, [zoneName]);

    const loadMyOrders = () => {
        return getMyOrders()
            .then((r) => setMyOrders(r.data))
            .catch(() => {
            });
    };

    // Polling GPS ogni 3 secondi
    useEffect(() => {
        if (!navigator.geolocation) {
            setLocationRequired(true);
            return;
        }

        const sendPosition = () => {
            navigator.geolocation.getCurrentPosition(
                (pos) => {
                    const {latitude, longitude} = pos.coords;
                    setLocationRequired(false);
                    setRiderPos({lat: latitude, lng: longitude});
                    updateRiderPosition(latitude, longitude).catch(() => {
                    });
                },
                (error) => {
                    if (isLocationAccessError(error)) {
                        setLocationRequired(true);
                    }
                }
            );
        };

        sendPosition();
        const iv = setInterval(sendPosition, 3000);
        return () => clearInterval(iv);
    }, []);

    // Polling ordini ogni 2 secondi
    useEffect(() => {
        if (locationRequired) return;
        const poll = setInterval(() => {
            if (!document.hidden) {
                getAvailableOrders().then((r) => setOrders(r.data)).catch(() => {
                });
                loadMyOrders();
                refreshBalance();
            }
        }, 2000);
        return () => clearInterval(poll);
    }, [locationRequired, refreshBalance]);

    useEffect(() => {
        if (locationRequired) return;
        if (tab === "available") {
            getAvailableOrders().then((r) => setOrders(r.data)).catch(() => {
            });
            loadMyOrders();
            refreshBalance();
        }
        if (tab === "history") {
            refreshBalance();
            loadMyOrders();
        }
        if (tab === "map") refreshBalance();
    }, [locationRequired, tab, refreshBalance]);

    useEffect(() => {
        if (tab !== "map" && mapOrder?.status === "DELIVERED") {
            setMapOrder(null);
            setEta(null);
        }
    }, [tab, mapOrder?.status]);

    // GPS sulla mappa per ETA
    useEffect(() => {
        if (locationRequired) return;
        if (tab !== "map" || !mapOrder) return;
        if (!navigator.geolocation) {
            setGpsStatus("error");
            setLocationRequired(true);
            return;
        }

        setGpsStatus("tracking");
        const send = () => {
            navigator.geolocation.getCurrentPosition(
                (pos) => {
                    const {latitude, longitude} = pos.coords;
                    setRiderPos({lat: latitude, lng: longitude});
                    updateRiderPosition(latitude, longitude).catch(() => {
                    });

                    const toRestaurant =
                        mapOrder?.status === "PREPARING" &&
                        mapOrder?.restaurantLatitude && mapOrder?.restaurantLongitude
                            ? etaMin(distKm(
                                latitude, longitude,
                                mapOrder.restaurantLatitude,
                                mapOrder.restaurantLongitude
                            ))
                            : null;

                    const toCustomer =
                        mapOrder?.customerLatitude && mapOrder?.customerLongitude
                            ? etaMin(distKm(
                                mapOrder?.status === "PREPARING" && mapOrder?.restaurantLatitude && mapOrder?.restaurantLongitude
                                    ? mapOrder.restaurantLatitude
                                    : latitude,
                                mapOrder?.status === "PREPARING" && mapOrder?.restaurantLatitude && mapOrder?.restaurantLongitude
                                    ? mapOrder.restaurantLongitude
                                    : longitude,
                                mapOrder.customerLatitude,
                                mapOrder.customerLongitude
                            ))
                            : null;

                    setEta({
                        toRestaurant: toRestaurant ?? undefined,
                        toCustomer: toCustomer ?? undefined,
                    });
                },
                (error) => {
                    setGpsStatus("error");
                    if (isLocationAccessError(error)) {
                        setLocationRequired(true);
                    }
                }
            );
        };

        send();
        const iv = setInterval(send, 10000);
        return () => {
            clearInterval(iv);
            setGpsStatus("idle");
        };
    }, [locationRequired, tab, mapOrder]);

    const apply = async (orderId) => {
        setSubmitting(true);
        try {
            await applyForOrder(orderId);
            toast.success("Application sent");
            setTab("history");
        } catch (e) {
            toast.error(parseError(e));
        } finally {
            setSubmitting(false);
            await refreshBalance();
        }
    };

    // Notifica quando un ordine viene assegnato al rider
    useEffect(() => {
        const selectedOrders = myOrders.filter(
            (o) => o.status === "PREPARING" && Number(o.riderId) === sessionRiderId
        );

        selectedOrders.forEach((order) => {
            if (notifiedSelectedOrdersRef.current.has(order.id)) return;

            const hasRestaurantCoords = order?.restaurantLatitude && order?.restaurantLongitude;
            if (!hasRestaurantCoords) {
                toast.success("Order assigned to you");
                notifiedSelectedOrdersRef.current.add(order.id);
                return;
            }

            const restaurantLat = parseFloat(order.restaurantLatitude);
            const restaurantLng = parseFloat(order.restaurantLongitude);
            const currentPos = riderPos ?? {lat: restaurantLat, lng: restaurantLng};

            const dRest = distKm(currentPos.lat, currentPos.lng, restaurantLat, restaurantLng);
            const dCust =
                order.customerLatitude && order.customerLongitude
                    ? distKm(
                        restaurantLat, restaurantLng,
                        parseFloat(order.customerLatitude),
                        parseFloat(order.customerLongitude)
                    )
                    : null;

            const newEta = {
                toRestaurant: etaMin(dRest),
                toCustomer: dCust ? etaMin(dCust) : null,
            };
            setEta(newEta);

            toast.success(
                dCust
                    ? `Selected! ${formatEtaMinutes(newEta.toRestaurant)} to restaurant, ${formatEtaMinutes(newEta.toCustomer)} to customer`
                    : `Selected! ${formatEtaMinutes(newEta.toRestaurant)} to restaurant`
            );

            notifiedSelectedOrdersRef.current.add(order.id);
        });
    }, [myOrders, riderPos, sessionRiderId, toast]);

    const setPickedUp = async (id) => {
        const orderCode = askOrderCode("pickup", toast);
        if (orderCode == null) return;

        try {
            await markPickedUp(id, orderCode);
            toast.success("Marked as picked up");
            await loadMyOrders();
            await refreshBalance();
            setTab("history");
        } catch (e) {
            toast.error(parseError(e));
        }
    };

    const closeOrder = async (id) => {
        const orderCode = askOrderCode("delivery", toast);
        if (orderCode == null) return;

        try {
            await markDelivered(id, orderCode);
            toast.success("Order marked as delivered");
            setMapOrder(null);
            setEta(null);
            await loadMyOrders();
            await refreshBalance();
            setTab("history");
        } catch (e) {
            toast.error(parseError(e));
        }
    };

    const enrichedMapOrder =
        mapOrder && riderPos
            ? {
                ...mapOrder,
                riderLatitude: riderPos.lat,
                riderLongitude: riderPos.lng,
            }
            : mapOrder;

    if (locationRequired) {
        return (
            <div className="dashboard-page rider-location-required-page">
                <div className="rider-location-required-card fade-in">
                    <h2 className="section-title" style={{marginBottom: "0.6rem"}}>Location access required</h2>
                    <p className="order-meta" style={{fontSize: "0.95rem"}}>
                        Location is needed to understand which orders to assign, delivery priority, route updates and
                        more
                    </p>
                    <p className="order-meta" style={{fontSize: "0.95rem", marginTop: "0.6rem"}}>
                        Enable / permit it in your browser settings, then reload the page
                    </p>
                </div>
            </div>
        );
    }

    return (
        <div className="dashboard-page">
            <div className="dashboard-header fade-in">
                <h1>Hello, {username} 👋</h1>
                <p className="dashboard-zone">📍 {zoneName || "—"}</p>
            </div>

            <div className="stats-row stagger">
                <div className="stat-card fade-in"><span className="stat-num">€{totalEarned.toFixed(2)}</span><span
                    className="stat-label">Total earnings</span></div>
                <div className="stat-card fade-in"><span className="stat-num">{deliveredCount}</span><span
                    className="stat-label">Completed</span></div>
                <div className="stat-card fade-in"><span className="stat-num">{activeCount}</span><span
                    className="stat-label">Active</span></div>
                <div className="stat-card fade-in"><span className="stat-num">{orders.length}</span><span
                    className="stat-label">Available</span></div>
            </div>

            <div className="dashboard-tabs">
                {[
                    {key: "available", label: "🏍️ Available orders"},
                    {key: "history", label: "📋 My deliveries"},
                    {key: "map", label: "🗺️ Map"},
                ].map((t) => (
                    <button key={t.key} className={`dash-tab ${tab === t.key ? "active" : ""}`}
                            onClick={() => setTab(t.key)}>
                        {t.label}
                    </button>
                ))}
            </div>

            {tab === "available" && (
                <div className="fade-in">
                    <div style={{
                        display: "flex",
                        justifyContent: "space-between",
                        alignItems: "center",
                        marginBottom: "1rem"
                    }}>
                        <h2 className="section-title" style={{margin: 0}}>Orders in your city</h2>
                    </div>
                    {orders.length === 0 && <p className="empty-msg">No orders available right now</p>}
                    <div className="order-list stagger">
                        {orders.map((o) => (
                            <div key={o.id} className="order-row fade-in">
                                <div className="order-info">
                                    <p className="order-id">Order #{o.id}</p>
                                    <p className="order-meta">🍽️ {o.restaurantName}</p>
                                    {o.customerAddress && <p className="order-meta">📦 {o.customerAddress}</p>}
                                    {o.compensation && <p className="order-meta order-pay">Compensation:
                                        €{Number(o.compensation).toFixed(2)}</p>}
                                </div>
                                <div className="order-actions">
                                    <button className="btn-outline btn-sm" onClick={() => {
                                        setMapOrder(o);
                                        setTab("map");
                                    }}>
                                        🗺️
                                    </button>
                                    <button className="btn-primary btn-sm" onClick={() => apply(o.id)}
                                            disabled={submitting}>
                                        Apply
                                    </button>
                                </div>
                            </div>
                        ))}
                    </div>
                </div>
            )}

            {tab === "history" && (
                <div className="fade-in">
                    <h2 className="section-title">My deliveries</h2>
                    {myOrders.length === 0 && <p className="empty-msg">No deliveries found</p>}
                    <div className="order-list stagger">
                        {myOrders.map((o) => {
                            const isAssignedToMe = Number(o.riderId) === sessionRiderId;
                            const canCallOnAssignedActive =
                                ["PREPARING", "PICKED_UP"].includes(o.status) && isAssignedToMe;
                            const restaurantPhoneHref = canCallOnAssignedActive ? getPhoneHref(o.restaurantPhone) : null;
                            const customerPhoneHref = canCallOnAssignedActive ? getPhoneHref(o.customerPhone) : null;

                            return (
                                <div key={o.id} className="order-row fade-in">
                                    <div className="order-info">
                                        <p className="order-id">Order #{o.id}</p>
                                        <p className="order-meta">{new Date(o.orderDate).toLocaleString("en-GB")}</p>
                                        {o.total &&
                                            <p className="order-meta order-pay">€{Number(o.total * 0.1).toFixed(2)}</p>}
                                    </div>
                                    <div className="order-actions">
                                        {o.status === "PREPARING" && Number(o.riderId) === 0 && (
                                            <span
                                                className="order-meta">Server is selecting the best rider available...</span>
                                        )}
                                        {o.status === "PREPARING" && isAssignedToMe && (
                                            <>
                                                {restaurantPhoneHref && (
                                                    <button className="btn-outline btn-sm"
                                                            onClick={() => open(restaurantPhoneHref)}>
                                                        📞 Call restaurant
                                                    </button>
                                                )}
                                                {customerPhoneHref && (
                                                    <button className="btn-outline btn-sm"
                                                            onClick={() => open(customerPhoneHref)}>
                                                        📞 Call customer
                                                    </button>
                                                )}
                                                <button className="btn-outline btn-sm" onClick={() => {
                                                    setMapOrder(o);
                                                    setTab("map");
                                                }}>
                                                    🗺️ Track
                                                </button>
                                                <button className="btn-primary btn-sm" onClick={() => setPickedUp(o.id)}
                                                        disabled={submitting}>
                                                    📦 Picked up
                                                </button>
                                            </>
                                        )}
                                        {o.status === "PICKED_UP" && (
                                            <>
                                                {restaurantPhoneHref && (
                                                    <button className="btn-outline btn-sm"
                                                            onClick={() => open(restaurantPhoneHref)}>
                                                        📞 Call restaurant
                                                    </button>
                                                )}
                                                {customerPhoneHref && (
                                                    <button className="btn-outline btn-sm"
                                                            onClick={() => open(customerPhoneHref)}>
                                                        📞 Call customer
                                                    </button>
                                                )}
                                                <button className="btn-outline btn-sm" onClick={() => {
                                                    setMapOrder(o);
                                                    setTab("map");
                                                }}>
                                                    🗺️ Track
                                                </button>
                                                <button className="btn-primary btn-sm" onClick={() => closeOrder(o.id)}
                                                        disabled={submitting}>
                                                    ✓ Delivered
                                                </button>
                                            </>
                                        )}
                                        <StatusBadge status={o.status}/>
                                    </div>
                                </div>
                            );
                        })}
                    </div>
                    {myOrders.length > 0 && (
                        <div className="earnings-summary fade-in">
                            <span>Total earned</span><strong>€{totalEarned.toFixed(2)}</strong>
                        </div>
                    )}
                </div>
            )}

            {tab === "map" && (
                <div className="fade-in">
                    <div style={{
                        display: "flex",
                        justifyContent: "space-between",
                        alignItems: "center",
                        marginBottom: "0.5rem"
                    }}>
                        <h2 className="section-title" style={{margin: 0}}>
                            {mapOrder ? `Order #${mapOrder.id}` : `City map — ${zoneName}`}
                        </h2>
                        <span style={{
                            fontSize: "0.78rem",
                            color: gpsStatus === "tracking" ? "var(--accent)" : gpsStatus === "error" ? "var(--danger)" : "#aaa"
                        }}>
                            {gpsStatus === "tracking" ? "📡 GPS active" : gpsStatus === "error" ? "⚠️ GPS unavailable" : ""}
                        </span>
                    </div>
                    {eta && (
                        <div style={{display: "flex", gap: "1rem", marginBottom: "0.75rem", flexWrap: "wrap"}}>
                            {eta.toRestaurant != null && (
                                <div className="stat-card fade-in" style={{flex: 1, minWidth: 120}}>
                                    <span className="stat-num"
                                          style={{fontSize: "1.3rem"}}>{formatEtaMinutes(eta.toRestaurant)}</span>
                                    <span className="stat-label">Rider → Restaurant</span>
                                </div>
                            )}
                            {eta.toCustomer != null && (
                                <div className="stat-card fade-in" style={{flex: 1, minWidth: 120}}>
                                    <span className="stat-num"
                                          style={{fontSize: "1.3rem"}}>{formatEtaMinutes(eta.toCustomer)}</span>
                                    <span className="stat-label">Restaurant → Customer</span>
                                </div>
                            )}
                        </div>
                    )}
                    <MapView order={enrichedMapOrder} role="rider" zone={activeZone} riderPos={riderPos}
                             profileArea={profileArea}/>
                </div>
            )}
        </div>
    );
}