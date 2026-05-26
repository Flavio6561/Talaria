// RestaurantDashboard.jsx — restaurant dashboard.
// Tabs: Incoming orders, Active, History, Map.
// Features: English UI, toast notifications, zone zoom, error code handling.

import {useEffect, useMemo, useState} from "react";
import {
    cancelOrder,
    confirmOrder,
    createRestaurantMenuItem,
    deleteRestaurantMenuItem,
    getMyOrders,
    getOrderStatus,
    getRestaurantMenu,
    getZones,
    parseError,
    updateRestaurantMenuItem,
    updateRestaurantOpeningTime,
} from "../api/api";
import {useLoading} from "../context/LoadingContext";
import {useAuth} from "../context/AuthContext";
import {useToast} from "../components/Toast";
import StatusBadge from "../components/StatusBadge";
import MapView from "../components/MapView";
import {useDisplayAddress} from "../hooks/useDisplayAddress";
import "./Dashboard.css";

function getPhoneHref(phone) {
    if (!phone) return null;
    const normalized = String(phone).replace(/\s+/g, "");
    return normalized ? `tel:${normalized}` : null;
}

function formatOrderCode(orderCode) {
    const parsed = Number(orderCode);
    if (!Number.isInteger(parsed) || parsed <= 0) return null;
    return String(parsed).padStart(6, "0");
}

export default function RestaurantDashboard() {
    const zoneName = localStorage.getItem("zoneName") ?? localStorage.getItem("zona") ?? "";
    const username = localStorage.getItem("username") ?? "Restaurant";
    const {startLoading, stopLoading} = useLoading();
    const {user, refreshBalance} = useAuth();
    const restaurantName = localStorage.getItem("name") ?? user?.name ?? username;
    const totalRevenue = parseFloat(localStorage.getItem("balance"));
    const toast = useToast();
    const [timeForm, setTimeForm] = useState({
        openingTime: user?.openingTime?.slice(0, 5) ?? "",
        closingTime: user?.closingTime?.slice(0, 5) ?? "",
    });

    const displayAddress = useDisplayAddress({
        userPin: null,
        userAddress: user?.address ?? localStorage.getItem("address") ?? "",
        zoneName: zoneName || user?.zoneName || "",
    });

    const [orders, setOrders] = useState([]);
    const [tab, setTab] = useState("incoming");
    const [submitting, setSubmitting] = useState(false);
    const [msg, setMsg] = useState({});
    const [mapOrder, setMapOrder] = useState(null);
    const [menuItems, setMenuItems] = useState([]);
    const [menuForm, setMenuForm] = useState({name: "", price: "", timer: ""});
    const [editingItemId, setEditingItemId] = useState(null);
    const [activeZone, setActiveZone] = useState(null);
    const profileArea = useMemo(() => ({
        latitude: user?.latitude ?? null,
        longitude: user?.longitude ?? null,
        radiusMeters: user?.radiusMeters ?? null,
        label: user?.name ?? "Your restaurant",
    }), [user?.latitude, user?.longitude, user?.radiusMeters, user?.name]);

    useEffect(() => {
        getZones()
            .then(res => {
                const match = res.data.find(
                    z => z.id === zoneName || z.name === zoneName
                );
                if (match) setActiveZone(match);
            })
            .catch(() => {
            });
    }, [zoneName]);

    const loadOrders = (withLoader = true) => {
        if (withLoader) startLoading();
        return getMyOrders()
            .then(r => setOrders(r.data))
            .catch(() => {
            })
            .finally(() => {
                if (withLoader) stopLoading();
            });
    };

    const toSqlTime = (value) => {
        if (!value) return "";
        return value.length === 5 ? `${value}:00` : value;
    };

    const loadMenu = () => {
        const restaurantId = user?.id;
        if (!restaurantId) return Promise.resolve();
        startLoading();
        return getRestaurantMenu(restaurantId)
            .then(r => setMenuItems(r.data ?? []))
            .catch(() => {
            })
            .finally(stopLoading);
    };

    useEffect(() => {
        loadOrders();
        loadMenu();
    }, [user?.id]);

    useEffect(() => {
        const poll = setInterval(() => {
            if (!document.hidden) {
                loadOrders(false);
                refreshBalance();
                if (tab === "map" && mapOrder?.id) {
                    getOrderStatus(mapOrder.id)
                        .then(r => setMapOrder(r.data))
                        .catch(() => {
                        });
                }
            }
        }, 2000);
        return () => clearInterval(poll);
    }, [tab, mapOrder?.id]);

    useEffect(() => {
        refreshBalance();

        if (tab === "incoming" || tab === "active" || tab === "history")
            loadOrders();

        if (tab === "menu")
            loadMenu();
    }, [tab, user?.id, refreshBalance]);

    useEffect(() => {
        if (tab !== "map" && mapOrder?.status === "DELIVERED") {
            setMapOrder(null);
        }
    }, [tab, mapOrder?.status]);

    const confirm = async (id) => {
        setSubmitting(true);
        startLoading();
        try {
            await confirmOrder(id);
            setMsg(m => ({...m, [id]: "Confirmed ✓"}));
            await loadOrders();
            await refreshBalance();
            setTimeout(() => setMsg(m => {
                const n = {...m};
                delete n[id];
                return n;
            }), 3000);
        } catch (e) {
            toast.error(parseError(e));
        } finally {
            setSubmitting(false);
            stopLoading();
        }
    };

    const cancel = async (id) => {
        if (!window.confirm("Cancel this order?")) return;
        setSubmitting(true);
        startLoading();
        try {
            await cancelOrder(id);
            setMsg(m => ({...m, [id]: "Cancelled"}));
            await loadOrders();
            await refreshBalance();
        } catch (e) {
            toast.error(parseError(e));
        } finally {
            setSubmitting(false);
            stopLoading();
        }
    };

    const resetMenuForm = () => {
        setMenuForm({name: "", price: "", timer: ""});
        setEditingItemId(null);
    };

    const submitMenuItem = async (e) => {
        e.preventDefault();
        const payload = {
            name: menuForm.name.trim(),
            price: Number(menuForm.price),
            timer: Number(menuForm.timer),
        };
        if (!payload.name) {
            toast.error("Item name is required.");
            return;
        }
        if (!Number.isFinite(payload.price) || payload.price < 0) {
            toast.error("Price must be a positive number.");
            return;
        }
        if (!Number.isInteger(payload.timer) || payload.timer < 0) {
            toast.error("Preparation time must be a positive integer.");
            return;
        }

        setSubmitting(true);
        startLoading();
        try {
            if (editingItemId) {
                await updateRestaurantMenuItem(editingItemId, payload);
                toast.success("Menu item updated");
            } else {
                await createRestaurantMenuItem(payload);
                toast.success("Menu item created");
            }
            resetMenuForm();
            await loadMenu();
            await refreshBalance();
        } catch (e2) {
            toast.error(parseError(e2));
        } finally {
            setSubmitting(false);
            stopLoading();
        }
    };

    const startEditMenuItem = (item) => {
        setEditingItemId(item.id);
        setMenuForm({
            name: item.name ?? "",
            price: String(item.price ?? ""),
            timer: String(item.timer ?? ""),
        });
    };

    const removeMenuItem = async (id) => {
        if (!window.confirm("Delete this menu item?")) return;
        setSubmitting(true);
        startLoading();
        try {
            await deleteRestaurantMenuItem(id);
            toast.success("Menu item deleted");
            if (editingItemId === id) resetMenuForm();
            await loadMenu();
            await refreshBalance();
        } catch (e) {
            toast.error(parseError(e));
        } finally {
            setSubmitting(false);
            stopLoading();
        }
    };

    const trackOrderOnMap = (o) => {
        setMapOrder(o);
        setTab("map");
        getOrderStatus(o.id)
            .then(r => setMapOrder(r.data))
            .catch(() => {
            });
    };

    const pending = orders.filter(o => o.status === "CREATED");
    const active = orders.filter(o => ["PREPARING", "PICKED_UP"].includes(o.status));
    const done = orders.filter(o => ["DELIVERED", "CANCELLED"].includes(o.status));

    return (
        <div className="dashboard-page">
            <div className="dashboard-header fade-in">
                <h1>Hello, {restaurantName} 👋</h1>
                <div className="dashboard-meta-row">
                    <div className="dashboard-zone-row">
                        <span className="dashboard-zone">📍 {zoneName || user?.zoneName || "—"}</span>
                    </div>
                    {displayAddress && (
                        <span className="dashboard-address">🏠 {displayAddress}</span>
                    )}
                </div>
            </div>

            <div className="stats-row stagger">
                <div className="stat-card fade-in"><span className="stat-num"
                                                         style={{color: "var(--warning)"}}>{pending.length}</span><span
                    className="stat-label">Pending</span></div>
                <div className="stat-card fade-in"><span className="stat-num">{active.length}</span><span
                    className="stat-label">Active</span></div>
                <div className="stat-card fade-in"><span
                    className="stat-num">{done.filter(o => o.status === "DELIVERED").length}</span><span
                    className="stat-label">Completed</span></div>
                <div className="stat-card fade-in"><span className="stat-num">€{totalRevenue.toFixed(2)}</span><span
                    className="stat-label">Revenue</span></div>
            </div>

            <div className="dashboard-tabs">
                {[
                    {key: "incoming", label: "⚡ Incoming"},
                    {key: "active", label: "🔄 Active"},
                    {key: "history", label: "📋 History"},
                    {key: "menu", label: "🍽️ Menu"},
                    {key: "map", label: "🗺️ Map"},
                    {key: "time", label: "🕛️ Edit Time"},
                ].map(t => (
                    <button key={t.key} className={`dash-tab ${tab === t.key ? "active" : ""}`}
                            onClick={() => setTab(t.key)}>
                        {t.label}
                        {t.key === "incoming" && pending.length > 0 &&
                            <span className="tab-badge">{pending.length}</span>}
                    </button>
                ))}
            </div>

            {tab === "incoming" && (
                <div className="fade-in">
                    <h2 className="section-title">New orders to confirm</h2>
                    {pending.length === 0 && <p className="empty-msg">No new orders</p>}
                    <div className="order-list stagger">
                        {pending.map(o => {
                            const customerPhoneHref = getPhoneHref(o.customerPhone);

                            return (
                                <div key={o.id} className="order-row order-row--highlight fade-in">
                                    <div className="order-info">
                                        <p className="order-id">Order #{o.id}</p>
                                        <p className="order-meta">{new Date(o.orderDate).toLocaleString("en-GB")}</p>
                                        {o.total &&
                                            <p className="order-meta order-pay">€{Number(o.total).toFixed(2)}</p>}
                                        {o.items && (
                                            <ul className="order-items-preview">
                                                {o.items.map((it, i) => <li key={i}>{it.name} ×{it.quantity}</li>)}
                                            </ul>
                                        )}
                                    </div>
                                    <div className="order-actions"
                                         style={{flexDirection: "column", gap: "0.4rem", alignItems: "flex-end"}}>
                                        {customerPhoneHref && (
                                            <button className="btn-outline btn-sm"
                                                    onClick={() => open(customerPhoneHref)}>
                                                📞 Call customer
                                            </button>
                                        )}
                                        {msg[o.id]
                                            ? <span className="order-msg">{msg[o.id]}</span>
                                            : <>
                                                <button className="btn-primary btn-sm" onClick={() => confirm(o.id)}
                                                        disabled={submitting}>✓ Confirm
                                                </button>
                                                <button className="btn-outline btn-sm" onClick={() => cancel(o.id)}
                                                        disabled={submitting}
                                                        style={{borderColor: "var(--danger)", color: "var(--danger)"}}>✕
                                                    Cancel
                                                </button>
                                            </>
                                        }
                                    </div>
                                </div>
                            );
                        })}
                    </div>
                </div>
            )}

            {tab === "active" && (
                <div className="fade-in">
                    <h2 className="section-title">Orders in preparation / delivery</h2>
                    {active.length === 0 && <p className="empty-msg">No active orders</p>}
                    <div className="order-list stagger">
                        {active.map(o => {
                            const customerPhoneHref = getPhoneHref(o.customerPhone);
                            const riderPhoneHref =
                                Number(o.riderId) > 0 && ["PREPARING", "PICKED_UP"].includes(o.status)
                                    ? getPhoneHref(o.riderPhone)
                                    : null;
                            const pickupCode = o.status === "PREPARING" && Number(o.riderId) > 0 ? formatOrderCode(o.orderCode) : null;

                            return (
                                <div key={o.id} className="order-row fade-in">
                                    <div className="order-info">
                                        <p className="order-id">Order #{o.id}</p>
                                        <p className="order-meta">{new Date(o.orderDate).toLocaleString("en-GB")}</p>
                                        {o.riderName && <p className="order-meta">🏍️ Rider: {o.riderName}</p>}
                                        {pickupCode && (
                                            <p className="order-meta order-code">Pickup code: {pickupCode}</p>
                                        )}
                                        {o.status === "PICKED_UP" && Number.isFinite(Number(o.riderLatitude)) && Number.isFinite(Number(o.riderLongitude)) && (
                                            <p className="order-meta">
                                                📡 Rider
                                                position: {Number(o.riderLatitude).toFixed(5)}, {Number(o.riderLongitude).toFixed(5)}
                                            </p>
                                        )}
                                    </div>
                                    <div className="order-actions">
                                        {customerPhoneHref && (
                                            <button className="btn-outline btn-sm"
                                                    onClick={() => open(customerPhoneHref)}>
                                                📞 Call customer
                                            </button>
                                        )}
                                        {riderPhoneHref && (
                                            <button className="btn-outline btn-sm" onClick={() => open(riderPhoneHref)}>
                                                📞 Call rider
                                            </button>
                                        )}
                                        {o.status === "PREPARING" && (
                                            <button
                                                className="btn-outline btn-sm"
                                                onClick={() => cancel(o.id)}
                                                disabled={submitting}
                                                style={{borderColor: "var(--danger)", color: "var(--danger)"}}
                                            >
                                                ✕ Cancel
                                            </button>
                                        )}
                                        {o.status === "PREPARING" && Number(o.riderId) <= 0 ? (
                                            <span className="order-meta">Waiting for a rider...</span>
                                        ) : (
                                            <button className="btn-outline btn-sm" onClick={() => trackOrderOnMap(o)}>
                                                🗺️ Track
                                            </button>
                                        )}
                                        <StatusBadge status={o.status}/>
                                    </div>
                                </div>
                            );
                        })}
                    </div>
                </div>
            )}

            {tab === "history" && (
                <div className="fade-in">
                    <h2 className="section-title">Order history</h2>
                    {done.length === 0 && <p className="empty-msg">No completed orders</p>}
                    <div className="order-list stagger">
                        {done.map(o => {
                            const customerPhoneHref = o.status !== "DELIVERED" ? getPhoneHref(o.customerPhone) : null;

                            return (
                                <div key={o.id} className="order-row fade-in">
                                    <div className="order-info">
                                        <p className="order-id">Order #{o.id}</p>
                                        <p className="order-meta">{new Date(o.orderDate).toLocaleString("en-GB")}</p>
                                        {o.total && o.status === "DELIVERED" &&
                                            <p className="order-meta order-pay">€{Number(o.total * 0.9).toFixed(2)}</p>}
                                    </div>
                                    <div className="order-actions">
                                        {customerPhoneHref && (
                                            <button className="btn-outline btn-sm"
                                                    onClick={() => open(customerPhoneHref)}>
                                                📞 Call customer
                                            </button>
                                        )}
                                        <StatusBadge status={o.status}/>
                                    </div>
                                </div>
                            );
                        })}
                    </div>
                    {done.filter(o => o.status === "DELIVERED").length > 0 && (
                        <div className="earnings-summary fade-in">
                            <span>Total revenue</span><strong>€{totalRevenue.toFixed(2)}</strong>
                        </div>
                    )}
                </div>
            )}

            {tab === "menu" && (
                <div className="fade-in">
                    <h2 className="section-title">Manage menu items</h2>
                    <form className="menu-manage-form" onSubmit={submitMenuItem}>
                        <input
                            type="text"
                            placeholder="Item name"
                            value={menuForm.name}
                            onChange={(e) => setMenuForm((p) => ({...p, name: e.target.value}))}
                            required
                        />
                        <input
                            type="number"
                            min="0"
                            step="0.01"
                            placeholder="Price (€)"
                            value={menuForm.price}
                            onChange={(e) => setMenuForm((p) => ({...p, price: e.target.value}))}
                            required
                        />
                        <input
                            type="number"
                            min="0"
                            step="1"
                            placeholder="Preparation time (min)"
                            value={menuForm.timer}
                            onChange={(e) => setMenuForm((p) => ({...p, timer: e.target.value}))}
                            required
                        />
                        <button className="btn-primary btn-sm" type="submit" disabled={submitting}>
                            {editingItemId ? "Save changes" : "Create item"}
                        </button>
                        {editingItemId && (
                            <button type="button" className="btn-outline btn-sm" onClick={resetMenuForm}>
                                Reset
                            </button>
                        )}
                    </form>

                    {menuItems.length === 0 && <p className="empty-msg">No menu items yet</p>}
                    <div className="menu-grid">
                        {menuItems.map(item => (
                            <div key={item.id} className="menu-item fade-in">
                                <div>
                                    <p className="item-name">{item.name}</p>
                                    <p className="item-time">⏱ {item.timer} min</p>
                                </div>
                                <div className="item-right">
                                    <span className="item-price">€{Number(item.price).toFixed(2)}</span>
                                    <button className="btn-outline btn-sm" onClick={() => startEditMenuItem(item)}
                                            disabled={submitting}>Edit
                                    </button>
                                    <button
                                        className="btn-outline btn-sm"
                                        onClick={() => removeMenuItem(item.id)}
                                        disabled={submitting}
                                        style={{borderColor: "var(--danger)", color: "var(--danger)"}}
                                    >
                                        Delete
                                    </button>
                                </div>
                            </div>
                        ))}
                    </div>
                </div>
            )}

            {tab === "map" && (
                <div className="fade-in">
                    <h2 className="section-title">
                        {mapOrder ? `Tracking order #${mapOrder.id}` : `City map — ${zoneName}`}
                    </h2>
                    {mapOrder && (
                        <p className="order-meta" style={{marginBottom: "1rem"}}>
                            Status: <StatusBadge status={mapOrder.status}/>
                        </p>
                    )}
                    <MapView order={mapOrder} role="restaurant" zone={activeZone} profileArea={profileArea}/>
                </div>
            )}

            {tab === "time" && (
                <div className="fade-in">
                    <h2 className="section-title">Opening hours</h2>
                    <div className="time-form">
                        <div>
                            <label>Opening time</label>
                            <input
                                type="time"
                                value={timeForm.openingTime}
                                onChange={(e) => setTimeForm(p => ({...p, openingTime: e.target.value}))}
                            />
                        </div>
                        <div>
                            <label>Closing time</label>
                            <input
                                type="time"
                                value={timeForm.closingTime}
                                onChange={(e) => setTimeForm(p => ({...p, closingTime: e.target.value}))}
                            />
                        </div>
                        <button
                            className="btn-primary"
                            disabled={submitting || !timeForm.openingTime || !timeForm.closingTime}
                            onClick={async () => {
                                setSubmitting(true);
                                startLoading();
                                try {
                                    await updateRestaurantOpeningTime(
                                        toSqlTime(timeForm.openingTime),
                                        toSqlTime(timeForm.closingTime)
                                    );
                                    toast.success("Opening hours updated");
                                } catch (e) {
                                    toast.error(parseError(e));
                                } finally {
                                    setSubmitting(false);
                                    stopLoading();
                                }
                            }}
                        >
                            Confirm
                        </button>
                    </div>
                </div>
            )}
        </div>
    );
}