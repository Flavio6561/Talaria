// CustomerDashboard.jsx — customer dashboard.
// Tabs: Order, My orders, Track, Wallet.
// Features: address autocomplete, toast notifications, balance display,
//           qty +/- in cart, toast on order confirm (not inline in cart),
//           "Change city" button, city zoom on map.

import {useCallback, useEffect, useMemo, useState} from "react";
import {useNavigate} from "react-router-dom";
import {
    addBalance,
    cancelOrder,
    createOrder,
    getErrorCode,
    getMyOrders,
    getOrderStatus,
    getRestaurantMenu,
    getRestaurants,
    getZones,
    parseError,
} from "../api/api";
import {useLoading} from "../context/LoadingContext";
import {useAuth} from "../context/AuthContext";
import {useToast} from "../components/Toast";
import StatusBadge from "../components/StatusBadge";
import MapView from "../components/MapView";
import RestaurantCard from "../components/RestaurantCard";
import {useDisplayAddress} from "../hooks/useDisplayAddress";
import "./Dashboard.css";

function validateOrder(cart, restaurantId) {
    if (!restaurantId) return "No restaurant selected";
    if (cart.length === 0) return "Your cart is empty";
    for (const item of cart) {
        if (!item.id) return "Invalid product in cart";
        if (item.qty < 1) return "Quantity must be at least 1";
    }
    return null;
}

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

export default function CustomerDashboard() {
    const zoneName = localStorage.getItem("zoneName") ?? localStorage.getItem("zona") ?? "";
    const username = localStorage.getItem("username") ?? "Customer";
    const {startLoading, stopLoading} = useLoading();
    const navigate = useNavigate();
    const {user, refreshBalance} = useAuth();
    const toast = useToast();

    const [activeZone, setActiveZone] = useState(null);
    const [userPin, setUserPin] = useState(() => {
        try {
            return JSON.parse(localStorage.getItem("userPin") ?? "null");
        } catch {
            return null;
        }
    });

    const displayAddress = useDisplayAddress({
        userPin,
        userAddress: user?.address ?? localStorage.getItem("address") ?? "",
        zoneName: zoneName || user?.zoneName || "",
    });

    const [tab, setTab] = useState("order");
    const [restaurants, setRestaurants] = useState([]);
    const [selectedRest, setSelectedRest] = useState(null);
    const [menu, setMenu] = useState([]);
    const [cart, setCart] = useState([]);
    const [orders, setOrders] = useState([]);
    const [trackedOrder, setTrackedOrder] = useState(null);
    const [submitting, setSubmitting] = useState(false);
    const [addBalanceAmt, setAddBalanceAmt] = useState("");
    const profileArea = useMemo(() => ({
        latitude: user?.latitude ?? null,
        longitude: user?.longitude ?? null,
        radiusMeters: user?.radiusMeters ?? null,
        label: user?.address ?? "Your address",
    }), [user?.latitude, user?.longitude, user?.radiusMeters, user?.address]);

    const loadOrders = useCallback(() => {
        return getMyOrders().then(r => setOrders(r.data)).catch(() => {
        });
    }, []);

    const loadRestaurants = useCallback(() => {
        return getRestaurants(zoneName)
            .then(r => {
                setRestaurants(r.data);
                setSelectedRest(prev => {
                    if (!prev) return prev;
                    const updated = r.data.find(rest => rest.id === prev.id);
                    return updated ?? prev;
                });
                if (r.data[0]?.latitude && r.data[0]?.longitude) {
                    setActiveZone(prev => prev ?? {
                        id: "",
                        name: zoneName,
                        latitude: r.data[0].latitude,
                        longitude: r.data[0].longitude,
                    });
                }
            })
            .catch(() => {
            });
    }, [zoneName]);

    const loadMenu = useCallback((restaurantId) => {
        if (!restaurantId) return Promise.resolve();
        return getRestaurantMenu(restaurantId)
            .then(r => setMenu(r.data))
            .catch(() => {
            });
    }, []);

    useEffect(() => {
        getZones().then(res => {
            const match = res.data.find(z => z.id === zoneName || z.name === zoneName);
            if (match) setActiveZone(match);
        }).catch(() => {
        });
    }, [zoneName]);

    useEffect(() => {
        try {
            const saved = JSON.parse(localStorage.getItem("userPin") ?? "null");
            setUserPin(saved);
        } catch {
            setUserPin(null);
        }
    }, [zoneName]);

    useEffect(() => {
        startLoading();
        loadRestaurants()
            .finally(stopLoading);
    }, [loadRestaurants, startLoading, stopLoading]);

    useEffect(() => {
        const globalPoll = setInterval(() => {
            if (!document.hidden) refreshBalance();
        }, 2000);
        return () => clearInterval(globalPoll);
    }, [refreshBalance]);

    const fetchTrackedOrder = useCallback(() => {
        if (trackedOrder?.id) {
            getOrderStatus(trackedOrder.id)
                .then(r => setTrackedOrder(r.data))
                .catch(() => {
                });
        }
    }, [trackedOrder?.id]);

    useEffect(() => {
        if (tab !== "map" && trackedOrder?.status === "DELIVERED") {
            setTrackedOrder(null);
        }
    }, [tab, trackedOrder?.status]);

    useEffect(() => {
        refreshBalance();

        if (tab === "order") {
            loadRestaurants();
            if (selectedRest?.id) {
                loadMenu(selectedRest.id);
            }
        } else if (tab === "history") {
            startLoading();
            loadOrders().finally(stopLoading);
        } else if (tab === "map") {
            fetchTrackedOrder();
        }

        const poll = setInterval(() => {
            if (document.hidden) return;
            if (tab === "order") {
                loadRestaurants();
                if (selectedRest?.id) {
                    loadMenu(selectedRest.id);
                }
            } else if (tab === "history") {
                loadOrders();
            } else if (tab === "map" && trackedOrder?.id) {
                getOrderStatus(trackedOrder.id)
                    .then(r => setTrackedOrder(r.data))
                    .catch(() => {
                    });
            }
        }, 2000);

        return () => clearInterval(poll);
    }, [tab, trackedOrder?.id, selectedRest?.id, fetchTrackedOrder, loadMenu, loadOrders, loadRestaurants, refreshBalance, startLoading, stopLoading]);

    const selectRestaurant = (rest) => {
        setSelectedRest(rest);
        setCart([]);
        startLoading();
        loadMenu(rest.id).finally(stopLoading);
    };

    const addToCart = (item) =>
        setCart(prev => {
            const ex = prev.find(c => c.id === item.id);
            return ex
                ? prev.map(c => c.id === item.id ? {...c, qty: c.qty + 1} : c)
                : [...prev, {...item, qty: 1}];
        });

    const decrementCart = (id) =>
        setCart(prev => prev
            .map(c => c.id === id ? {...c, qty: c.qty - 1} : c)
            .filter(c => c.qty > 0)
        );

    const removeFromCart = (id) => setCart(prev => prev.filter(c => c.id !== id));

    const cartTotal = cart.reduce((s, i) => s + i.price * i.qty, 0);
    const insufficientFunds = user?.balance !== undefined && user.balance < cartTotal;
    const restaurantClosed = selectedRest?.open === false;
    const cannotOrder = insufficientFunds || restaurantClosed;

    const submitOrder = async () => {
        const err = validateOrder(cart, selectedRest?.id);
        if (err) {
            toast.error(err);
            return;
        }
        if (insufficientFunds) {
            toast.error("Insufficient balance");
            return;
        }

        setSubmitting(true);
        startLoading();
        try {
            await createOrder({
                restaurantId: selectedRest.id,
                items: cart.map(i => ({productId: i.id, quantity: i.qty})),
            });
            toast.success("Order placed! Waiting for restaurant confirmation", 5000);
            setCart([]);
            setSelectedRest(null);
            await refreshBalance();
        } catch (e) {
            const code = getErrorCode(e);
            if (code === "INSUFFICIENT_FUNDS") {
                toast.error("Insufficient balance");
            } else {
                toast.error(parseError(e));
            }
        } finally {
            setSubmitting(false);
            stopLoading();
        }
    };

    const handleAddBalance = async () => {
        const amount = parseFloat(addBalanceAmt);
        startLoading();
        try {
            await addBalance(amount);
            toast.success(`€${amount.toFixed(2)} added to your balance`);
            setAddBalanceAmt("");
            await refreshBalance();
        } catch (e) {
            toast.error(parseError(e));
        } finally {
            stopLoading();
        }
    };

    const handleCancelOrder = async (id) => {
        if (!window.confirm("Cancel this order?")) return;
        startLoading();
        try {
            await cancelOrder(id);
            toast.success("Order cancelled");
            await loadOrders();
            await refreshBalance();
        } catch (e) {
            toast.error(parseError(e));
        } finally {
            stopLoading();
        }
    };

    const trackOrder = (o) => {
        setTrackedOrder(o);
        setTab("map");
        getOrderStatus(o.id)
            .then(r => setTrackedOrder(r.data))
            .catch(() => {
            });
    };

    return (
        <div className="dashboard-page">
            <div className="dashboard-header fade-in">
                <h1>Hello, {username} 👋</h1>
                <div className="dashboard-meta-row">
                    <div className="dashboard-zone-row">
                        <span className="dashboard-zone">📍 {zoneName || user?.zoneName || "—"}</span>
                        <button className="btn-change-zone" onClick={() => navigate("/zones")}>
                            Change city
                        </button>
                    </div>
                    {displayAddress && (
                        <span className="dashboard-address">🏠 {displayAddress}</span>
                    )}
                </div>
            </div>

            <div className="dashboard-tabs">
                {[
                    {key: "order", label: "🛒 Order"},
                    {key: "history", label: "📋 My orders"},
                    {key: "map", label: "🗺️ Map"},
                    {key: "wallet", label: "💶 Wallet"},
                ].map(t => (
                    <button key={t.key} className={`dash-tab ${tab === t.key ? "active" : ""}`}
                            onClick={() => setTab(t.key)}>
                        {t.label}
                    </button>
                ))}
            </div>

            {tab === "order" && (
                <div className="fade-in">
                    {!selectedRest ? (
                        <>
                            <h2 className="section-title">Available restaurants</h2>
                            {restaurants.length === 0 && <p className="empty-msg">No restaurants in your city</p>}
                            <div className="card-grid">
                                {restaurants.map(r => (
                                    <RestaurantCard key={r.id} restaurant={r} onSelect={selectRestaurant}/>
                                ))}
                            </div>
                        </>
                    ) : (
                        <>
                            <button className="btn-back" onClick={() => {
                                setSelectedRest(null);
                                setCart([]);
                            }}>
                                ← Back to restaurants
                            </button>
                            <div className="rest-detail-header">
                                <div>
                                    <h2 className="section-title"
                                        style={{marginBottom: "0.2rem"}}>{selectedRest.name}</h2>
                                    <p className="order-meta">📍 {selectedRest.address}</p>
                                    {selectedRest.open === false && (
                                        <p className="order-meta" style={{color: "var(--danger)", fontWeight: 600}}>
                                            🔴 Closed · Opens at {selectedRest.openingTime?.slice(0, 5)}
                                        </p>
                                    )}
                                    {selectedRest.open === true && (
                                        <p className="order-meta" style={{color: "var(--accent)", fontWeight: 600}}>
                                            🟢 Open · Closes at {selectedRest.closingTime?.slice(0, 5)}
                                        </p>
                                    )}
                                </div>
                            </div>
                            <h3 className="subsection-title">Menu</h3>
                            <div className="menu-grid">
                                {menu.map(item => {
                                    const inCart = cart.find(c => c.id === item.id);
                                    return (
                                        <div key={item.id} className="menu-item">
                                            <div>
                                                <p className="item-name">{item.name}</p>
                                                <p className="item-time">⏱ {item.timer} min</p>
                                            </div>
                                            <div className="item-right">
                                                <span className="item-price">€{Number(item.price).toFixed(2)}</span>
                                                {inCart ? (
                                                    <div className="qty-controls">
                                                        <button className="btn-qty"
                                                                onClick={() => decrementCart(item.id)}>−
                                                        </button>
                                                        <span className="qty-num">{inCart.qty}</span>
                                                        <button className="btn-qty" onClick={() => addToCart(item)}>+
                                                        </button>
                                                    </div>
                                                ) : (
                                                    <button className="btn-add"
                                                            onClick={() => addToCart(item)}>+</button>
                                                )}
                                            </div>
                                        </div>
                                    );
                                })}
                            </div>

                            {cart.length > 0 && (
                                <div className="cart-box scale-in">
                                    <h3>Your order</h3>
                                    {cart.map(c => (
                                        <div key={c.id} className="cart-row">
                                            <div style={{display: "flex", alignItems: "center", gap: "0.5rem"}}>
                                                <div className="qty-controls" style={{scale: "0.85"}}>
                                                    <button className="btn-qty" onClick={() => decrementCart(c.id)}>−
                                                    </button>
                                                    <span className="qty-num">{c.qty}</span>
                                                    <button className="btn-qty" onClick={() => addToCart(c)}>+</button>
                                                </div>
                                                <span>{c.name}</span>
                                            </div>
                                            <div style={{display: "flex", gap: "0.8rem", alignItems: "center"}}>
                                                <span>€{(c.price * c.qty).toFixed(2)}</span>
                                                <button className="cart-remove" onClick={() => removeFromCart(c.id)}>✕
                                                </button>
                                            </div>
                                        </div>
                                    ))}
                                    <div className="cart-total">Total: <strong>€{cartTotal.toFixed(2)}</strong></div>
                                    {user?.balance !== undefined && (
                                        <div className="cart-balance-note">
                                            Your balance: <strong>€{Number(user.balance).toFixed(2)}</strong>
                                            {insufficientFunds &&
                                                <span className="balance-warn"> — insufficient funds</span>}
                                        </div>
                                    )}
                                    <button
                                        className="btn-primary"
                                        onClick={submitOrder}
                                        disabled={submitting || cannotOrder}
                                        style={{
                                            backgroundColor: cannotOrder ? "#95a5a6" : "",
                                            cursor: cannotOrder ? "not-allowed" : "pointer"
                                        }}
                                    >
                                        {submitting
                                            ? "Placing order…"
                                            : restaurantClosed
                                                ? `Closed · Opens at ${selectedRest.openingTime?.slice(0, 5)}`
                                                : insufficientFunds
                                                    ? "Insufficient funds"
                                                    : "Confirm order"
                                        }
                                    </button>
                                </div>
                            )}
                        </>
                    )}
                </div>
            )}

            {tab === "history" && (
                <div className="fade-in">
                    <h2 className="section-title">Your orders</h2>
                    {orders.length === 0 && <p className="empty-msg">No orders found</p>}
                    <div className="order-list stagger">
                        {orders.map(o => {
                            const hasRider = Number(o.riderId) > 0;
                            const restaurantPhoneHref = getPhoneHref(o.restaurantPhone);
                            const riderPhoneHref = getPhoneHref(o.riderPhone);
                            const canTrack = (o.status === "PREPARING" && hasRider) || o.status === "PICKED_UP";
                            const canCallRestaurant = ["CREATED", "PREPARING", "CANCELLED"].includes(o.status) && restaurantPhoneHref;
                            const canCallRider = ["PREPARING", "PICKED_UP"].includes(o.status) && hasRider && riderPhoneHref;
                            const deliveryCode = o.status === "PICKED_UP" ? formatOrderCode(o.orderCode) : null;

                            return (
                                <div key={o.id} className="order-row fade-in">
                                    <div className="order-info">
                                        <p className="order-id">Order #{o.id}</p>
                                        <p className="order-meta">{new Date(o.orderDate).toLocaleString("en-GB")}</p>
                                        {o.restaurantName && <p className="order-meta">🍽️ {o.restaurantName}</p>}
                                        {deliveryCode && (
                                            <p className="order-meta order-code">Delivery code: {deliveryCode}</p>
                                        )}
                                        {o.total &&
                                            <p className="order-meta order-pay">€{Number(o.total).toFixed(2)}</p>}
                                    </div>
                                    <div className="order-actions">
                                        {o.status === "CREATED" && (
                                            <button className="btn-outline btn-sm"
                                                    onClick={() => handleCancelOrder(o.id)}>
                                                ✕ Cancel
                                            </button>
                                        )}
                                        {canCallRestaurant && (
                                            <button className="btn-outline btn-sm"
                                                    onClick={() => open(restaurantPhoneHref)}>
                                                📞 Call restaurant
                                            </button>
                                        )}
                                        {canCallRider && (
                                            <button className="btn-outline btn-sm" onClick={() => open(riderPhoneHref)}>
                                                📞 Call rider
                                            </button>
                                        )}
                                        {o.status === "PREPARING" && !hasRider && (
                                            <span className="order-meta">Waiting for a rider...</span>
                                        )}
                                        {canTrack && (
                                            <button className="btn-outline btn-sm" onClick={() => trackOrder(o)}>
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

            {tab === "map" && (
                <div className="fade-in">
                    <h2 className="section-title">
                        {trackedOrder ? `Tracking order #${trackedOrder.id}` : `City map — ${zoneName}`}
                    </h2>
                    {trackedOrder && (
                        <p className="order-meta" style={{marginBottom: "1rem"}}>
                            Status: <StatusBadge status={trackedOrder.status}/>
                            {trackedOrder.status === "PICKED_UP" && formatOrderCode(trackedOrder.orderCode) && (
                                <> · Delivery code: {formatOrderCode(trackedOrder.orderCode)}</>
                            )}
                        </p>
                    )}
                    <MapView order={trackedOrder} role="customer" zone={activeZone}
                             userPin={trackedOrder ? null : userPin}
                             profileArea={profileArea}/>
                </div>
            )}

            {tab === "wallet" && (
                <div className="fade-in">
                    <h2 className="section-title">Wallet</h2>
                    <div className="cart-box" style={{maxWidth: 380}}>
                        <div className="wallet-balance-row">
                            <span style={{fontSize: "1rem", color: "#666"}}>Current balance</span>
                            <strong className="wallet-balance-amount">
                                €{user?.balance !== undefined ? Number(user.balance).toFixed(2) : "—"}
                            </strong>
                        </div>
                        <p style={{fontSize: "1rem", color: "#666", margin: "0.75rem 0"}}>
                            Add credit
                        </p>
                        <div style={{display: "flex", gap: "0.5rem"}}>
                            <input
                                type="number" min="1" step="0.01" placeholder="e.g. 20.00"
                                value={addBalanceAmt} onChange={e => setAddBalanceAmt(e.target.value)}
                                style={{
                                    flex: 1, padding: "0.6rem 0.85rem", border: "1.5px solid var(--secondary-dark)",
                                    borderRadius: "var(--radius)", fontSize: "0.9rem", fontFamily: "Inter,sans-serif"
                                }}
                            />
                            <button className="btn-primary" style={{width: "auto", padding: "0.6rem 1.2rem"}}
                                    onClick={handleAddBalance}>
                                Add
                            </button>
                        </div>
                    </div>
                </div>
            )}
        </div>
    );
}
