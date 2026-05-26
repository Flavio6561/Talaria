// App.jsx — application root. Sets up global providers, routing and protected routes.
import {useEffect, useState} from "react";
import {BrowserRouter, Navigate, Route, Routes} from "react-router-dom";
import {AuthProvider, useAuth} from "./context/AuthContext";
import {LoadingProvider} from "./context/LoadingContext";
import {ToastProvider} from "./components/Toast";
import PageLoader from "./components/PageLoader";
import Navbar from "./components/Navbar";
import LoginPage from "./pages/LoginPage";
import ZonePage from "./pages/ZonePage";
import CustomerDashboard from "./pages/CustomerDashboard";
import RiderDashboard from "./pages/RiderDashboard";
import RestaurantDashboard from "./pages/RestaurantDashboard.jsx";


function PrivateRoute({children}) {
    const {user} = useAuth();
    return user ? children : <Navigate to="/login" replace/>;
}

function RoleRoute({role, children}) {
    const {user} = useAuth();
    if (!user) return <Navigate to="/login" replace/>;
    if (user.role !== role) return <Navigate to="/" replace/>;
    return children;
}

function AppLayout({children}) {
    return (
        <>
            <Navbar/>
            <main>{children}</main>
        </>
    );
}

function ServerOfflineBanner() {
    const [offlineReason, setOfflineReason] = useState(null);

    useEffect(() => {
        const handler = (e) => {
            setOfflineReason(e.detail);
            if (window.location.pathname === "/login") return;
            setTimeout(() => {
                localStorage.clear();
                window.location.href = "/login";
            }, 100);
        };
        window.addEventListener("server-offline", handler);
        return () => window.removeEventListener("server-offline", handler);
    }, []);

    useEffect(() => {
        document.body.style.pointerEvents = offlineReason ? "none" : "";
    }, [offlineReason]);

    if (!offlineReason) return null;

    return (
        <div style={{
            position: "fixed",
            top: 0, left: 0, right: 0,
            zIndex: 9999,
            backgroundColor: "#b91c1c",
            color: "white",
            textAlign: "center",
            padding: "12px",
            fontWeight: "bold",
            fontSize: "15px",
            pointerEvents: "all"
        }}>
            Server not reachable. Please retry later.
            <button
                onClick={() => {
                    localStorage.clear();
                    localStorage.setItem("serverOfflineRedirected", "true");
                    window.location.href = "/login";
                }}
                style={{
                    marginLeft: "16px",
                    padding: "4px 12px",
                    backgroundColor: "white",
                    color: "#b91c1c",
                    border: "none",
                    borderRadius: "4px",
                    fontWeight: "bold",
                    cursor: "pointer"
                }}
            >
                Retry
            </button>
        </div>
    );
}

function AppRoutes() {
    const {user} = useAuth();
    return (
        <Routes>
            {/* Root: dopo login vai sempre direttamente alla tua dashboard */}
            <Route path="/" element={
                !user
                    ? <Navigate to="/login" replace/>
                    : user.role === "customer"
                        ? <Navigate to="/customer" replace/>
                        : user.role === "rider"
                            ? <Navigate to="/rider" replace/>
                            : <Navigate to="/restaurant" replace/>
            }/>

            <Route path="/login" element={<LoginPage/>}/>

            {/* ZonePage accessibile solo da dentro la dashboard (customer e rider) */}
            <Route path="/zones" element={
                <PrivateRoute><AppLayout><ZonePage/></AppLayout></PrivateRoute>
            }/>

            <Route path="/customer" element={
                <RoleRoute role="customer"><AppLayout><CustomerDashboard/></AppLayout></RoleRoute>
            }/>
            <Route path="/rider" element={
                <RoleRoute role="rider"><AppLayout><RiderDashboard/></AppLayout></RoleRoute>
            }/>
            <Route path="/restaurant" element={
                <RoleRoute role="restaurant"><AppLayout><RestaurantDashboard/></AppLayout></RoleRoute>
            }/>

            <Route path="*" element={<Navigate to="/" replace/>}/>
        </Routes>
    );
}

export default function App() {
    return (
        <LoadingProvider>
            <ToastProvider>
                <AuthProvider>
                    <BrowserRouter>
                        <ServerOfflineBanner/>
                        <PageLoader/>
                        <AppRoutes/>
                    </BrowserRouter>
                </AuthProvider>
            </ToastProvider>
        </LoadingProvider>
    );
}