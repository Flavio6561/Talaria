// Navbar.jsx — top navigation bar. Shows logo, username, role, balance and logout button.

import {useAuth} from "../context/AuthContext";
import {useNavigate} from "react-router-dom";
import "./Navbar.css";

let logoSrc;
try {
    logoSrc = new URL("../assets/talaria-logo.png", import.meta.url).href;
} catch {
    logoSrc = null;
}

const ROLE_LABELS = {customer: "Customer", rider: "Rider", restaurant: "Restaurant"};

export default function Navbar() {
    const {user, signOut} = useAuth();
    const navigate = useNavigate();

    const handleLogout = () => {
        signOut();
        navigate("/login");
    };

    return (
        <nav className="navbar fade-in-fast">
            <div className="navbar-brand" onClick={() => navigate("/")}>
                {logoSrc ? <img src={logoSrc} alt="Talaria" className="navbar-logo-img"/> :
                    <span className="navbar-logo-fallback">✦</span>}
                <span className="navbar-name">Talaria</span>
            </div>

            {user && (
                <div className="navbar-right">
                    <div className="navbar-user-info">
                        <span className="navbar-username">{user.username}</span>
                        <div style={{display: "flex", gap: "0.4rem", alignItems: "center"}}>
                            <span className="navbar-role-badge">{ROLE_LABELS[user.role] ?? user.role}</span>
                            {/* Balance shown for customers — updated via refreshBalance in AuthContext */}
                            {user.role === "customer" && user.balance !== undefined && (
                                <span className="navbar-balance">€{Number(user.balance).toFixed(2)}</span>
                            )}
                        </div>
                    </div>
                    <button className="navbar-logout" onClick={handleLogout}>Sign out</button>
                </div>
            )}
        </nav>
    );
}