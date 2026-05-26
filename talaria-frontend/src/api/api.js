import axios from "axios";

const api = axios.create({baseURL: "/api", withCredentials: true});

const unwrapParsedValue = (value) => {
    if (value && typeof value === "object" && "parsedValue" in value) return value.parsedValue;
    return value;
};

api.interceptors.request.use((config) => {
    const token = localStorage.getItem("token");
    if (token) config.headers.Authorization = `Bearer ${token}`;
    return config;
});

const EXPECTED_PROTOCOL = "TTCP (Talaria Transmission Control Protocol)";

api.interceptors.response.use((response) => {

    const {protocol, messageType, message} = response.data;

    if (protocol !== EXPECTED_PROTOCOL) {
        console.error("Protocol mismatch:", protocol);
        return Promise.reject({
            response: {
                data: {message: "Server protocol error"}
            }
        });
    }

    const expectedType = response.config.expectedType;
    if (expectedType && messageType !== expectedType) {
        console.error(`Message type mismatch. Expected ${expectedType}, got ${messageType}`);
        return Promise.reject({
            response: {
                data: {message: `Server protocol type mismatch`}
            }
        });
    }

    response.data = message;
    return response;
}, (error) => {
    if (!error.response || error.response.status === 502) {
        window.dispatchEvent(new CustomEvent("server-offline", {detail: "unreachable"}));
    } else if (error.response.data && error.response.data.message && error.response.data.protocol === EXPECTED_PROTOCOL) {
        error.response.data = error.response.data.message;
    }

    if (error?.response?.status === 498) {
        sessionStorage.setItem("authExpiredMessage", "Session expired or token is invalid. Please sign in again");
        localStorage.clear();
        window.location.href = "/login";
    }
    return Promise.reject(error);
});

export function parseError(err) {
    const data = err?.response?.data;
    if (!data) return "Network error. Is the server running?";
    if (typeof data === "string") return data;
    if (data.message) return data.message;
    return "An unexpected error occurred";
}

export function getErrorCode(err) {
    return err?.response?.data?.code ?? null;
}

function sanitizeZoneName(zoneName) {
    if (!zoneName) return zoneName;
    return String(zoneName).replace(/^zone=/i, "").trim();
}

export const login = (username, password, role) => api.post("/login", {
    username, password, role
}, {expectedType: "LoginResponse"});

export const register = (data) => api.post("/register", data, {expectedType: "RegisterResponse"});
export const getZones = () => api.get("/zones", {expectedType: "ZoneListResponse"}).then(r => ({
    ...r, data: r.data.zones
}));
export const getProfile = () => api.get("/profile", {expectedType: "ProfileResponse"});

export const getRestaurants = (zoneName) => api.get("/restaurants", {
    params: {zone: sanitizeZoneName(zoneName)}, expectedType: "RestaurantListResponse"
}).then(r => ({...r, data: r.data.restaurants}));

export const getRestaurantMenu = (restaurantId) => api.get(`/restaurants/${restaurantId}/menu`, {expectedType: "MenuResponse"}).then(r => ({
    ...r, data: r.data.menu
}));

export const createOrder = (orderData) => api.post("/orders", orderData, {expectedType: "OrderCreateResponse"});
export const getMyOrders = () => api.get("/orders/mine", {expectedType: "OrderListResponse"}).then(r => ({
    ...r, data: r.data.orders
        .map(o => ({
            ...o,
            total: unwrapParsedValue(o.total),
            riderId: unwrapParsedValue(o.riderId),
            restaurantLatitude: unwrapParsedValue(o.restaurantLatitude),
            restaurantLongitude: unwrapParsedValue(o.restaurantLongitude),
            customerLatitude: unwrapParsedValue(o.customerLatitude),
            customerLongitude: unwrapParsedValue(o.customerLongitude),
            riderLatitude: unwrapParsedValue(o.riderLatitude),
            riderLongitude: unwrapParsedValue(o.riderLongitude),
            orderCode: unwrapParsedValue(o.orderCode),
        }))
        .sort((a, b) => {
            const da = new Date(a.orderDate ?? 0).getTime();
            const db = new Date(b.orderDate ?? 0).getTime();
            return db - da;
        })
}));
export const getOrderStatus = (id) => api.get(`/orders/${id}`, {expectedType: "OrderDetailResponse"}).then(r => ({
    ...r, data: {
        ...r.data,
        restaurantLatitude: unwrapParsedValue(r.data.restaurantLatitude),
        restaurantLongitude: unwrapParsedValue(r.data.restaurantLongitude),
        customerLatitude: unwrapParsedValue(r.data.customerLatitude),
        customerLongitude: unwrapParsedValue(r.data.customerLongitude),
        riderLatitude: unwrapParsedValue(r.data.riderLatitude),
        riderLongitude: unwrapParsedValue(r.data.riderLongitude),
        orderCode: unwrapParsedValue(r.data.orderCode),
    }
}));

export const confirmOrder = (id) => api.put(`/orders/${id}/state`, {status: "PREPARING"}, {expectedType: "GenericResponse"});

export const cancelOrder = (id) => api.delete(`/orders/${id}`, {expectedType: "GenericResponse"});
export const getAvailableOrders = () => api.get("/rider/orders", {expectedType: "RiderOrderListResponse"}).then(r => ({
    ...r, data: r.data.orders.map(o => ({
        ...o, total: o.total?.parsedValue ?? o.total ?? null, compensation: o.compensation ?? null,
    }))
}));

export const applyForOrder = (orderId) => api.post(`/rider/orders/${orderId}/apply`, {}, {expectedType: "GenericResponse"});

export const markPickedUp = (id, orderCode = 0) => api.put(`/orders/${id}/state`, {
    status: "PICKED_UP", orderCode,
}, {expectedType: "GenericResponse"});

export const markDelivered = (id, orderCode = 0) => api.put(`/orders/${id}/state`, {
    status: "DELIVERED", orderCode,
}, {expectedType: "GenericResponse"});

export const updateRiderPosition = (latitude, longitude) => api.put("/rider/position", {
    latitude, longitude
}, {expectedType: "GenericResponse"});

export const getRiderPosition = (riderId) => api.get(`/rider/${riderId}/position`, {expectedType: "RiderPositionResponse"});

export const addBalance = (amount) => api.post("/customer/balance", {amount}, {expectedType: "GenericResponse"});

export const updateCustomerPosition = (zoneName, address, latitude, longitude) => api.post("/customer/position", {
    zoneName, address, latitude, longitude
}, {expectedType: "GenericResponse"});

export const createRestaurantMenuItem = (data) => api.post("/restaurant/manage/items", data, {expectedType: "RestaurantManageItemResponse"});

export const updateRestaurantOpeningTime = (openingTime, closingTime) => api.put("/restaurant/manage/opening-time", {
    openingTime, closingTime
}, {expectedType: "GenericResponse"});

export const updateRestaurantMenuItem = (id, data) => api.put(`/restaurant/manage/items/${id}`, data, {expectedType: "RestaurantManageItemResponse"});

export const deleteRestaurantMenuItem = (id) => api.delete(`/restaurant/manage/items/${id}`, {expectedType: "RestaurantManageItemResponse"});

export async function searchAddress(query) {
    if (!query || query.length < 3) return [];
    const url = `https://nominatim.openstreetmap.org/search?q=${encodeURIComponent(query)}&countrycodes=it&format=json&addressdetails=1&limit=6`;
    const res = await fetch(url, {headers: {"Accept-Language": "it"}});
    return res.json();
}

export async function reverseGeocode(lat, lng) {
    const url = `https://nominatim.openstreetmap.org/reverse?lat=${lat}&lon=${lng}&format=json&addressdetails=1`;
    const res = await fetch(url, {headers: {"Accept-Language": "it"}});
    return res.json();
}

export default api;