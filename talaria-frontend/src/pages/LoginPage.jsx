// LoginPage.jsx — login and registration page. The only public route.
// Three roles: customer, rider, restaurant.
// Two tabs: "Sign in" and "Register".
// City and address fields use AddressAutocomplete (Nominatim).
// Backend error codes are translated to human-readable messages.

import {useEffect, useState} from "react";
import {useNavigate} from "react-router-dom";
import {useAuth} from "../context/AuthContext";
import {getZones, parseError, register as apiRegister} from "../api/api";
import {useToast} from "../components/Toast";
import AddressAutocomplete from "../components/AddressAutocomplete";
import "./LoginPage.css";

let logoSrc;
try {
    logoSrc = new URL("../assets/talaria-logo.png", import.meta.url).href;
} catch {
    logoSrc = null;
}

const ROLES = [
    {value: "customer", label: "Customer", icon: "🛍️"},
    {value: "rider", label: "Rider", icon: "🏍️"},
    {value: "restaurant", label: "Restaurant", icon: "🍽️"},
];

const toSqlTime = (value) => {
    if (!value) return "";
    return value.length === 5 ? `${value}:00` : value;
};

const REGISTER_FIELDS = {
    customer: [
        {name: "username", label: "Username", type: "text", placeholder: "mario_rossi"},
        {name: "firstName", label: "First name", type: "text", placeholder: "Mario"},
        {name: "lastName", label: "Last name", type: "text", placeholder: "Rossi"},
        {name: "zoneName", label: "City", type: "zone", placeholder: "Milan"},
        {name: "phone", label: "Phone", type: "tel", placeholder: "+39 333 1234567"},
        {name: "address", label: "Delivery address", type: "autocomplete", placeholder: "Via Roma 1, Milan"},
        {name: "password", label: "Password", type: "password", placeholder: "••••••••"},
    ],
    rider: [
        {name: "username", label: "Username", type: "text", placeholder: "luca_rider"},
        {name: "firstName", label: "First name", type: "text", placeholder: "Luca"},
        {name: "lastName", label: "Last name", type: "text", placeholder: "Bianchi"},
        {name: "zoneName", label: "City", type: "zone", placeholder: "Rome"},
        {name: "phone", label: "Phone", type: "tel", placeholder: "+39 333 1234567"},
        {name: "password", label: "Password", type: "password", placeholder: "••••••••"},
    ],
    restaurant: [
        {name: "name", label: "Restaurant name", type: "text", placeholder: "Trattoria da Luigi"},
        {name: "vatNumber", label: "VAT number", type: "text", placeholder: "IT12345678901"},
        {name: "zoneName", label: "City", type: "zone", placeholder: "Naples"},
        {name: "phone", label: "Phone", type: "tel_fixed", placeholder: "011 123 4567"},
        {name: "address", label: "Address", type: "autocomplete", placeholder: "Via Garibaldi 5, Naples"},
        {name: "openingTime", label: "Opening time", type: "time", placeholder: ""},
        {name: "closingTime", label: "Closing time", type: "time", placeholder: ""},
        {name: "password", label: "Password", type: "password", placeholder: "••••••••"},
    ],
};

const LOGIN_FIELDS = {
    customer: {label: "Username", placeholder: "mario_rossi"},
    rider: {label: "Username", placeholder: "luca_rider"},
    restaurant: {label: "VAT number", placeholder: "IT12345678901"},
};

const normalizeDigits = (value) => (value ?? "").toString().replace(/\D/g, "");

const extractZonePhonePrefixes = (zone) => {
    if (!zone) return [];
    const asArray = Array.isArray(zone.phonePrefixes) ? zone.phonePrefixes : [];
    return asArray
        .map(prefix => normalizeDigits(prefix))
        .filter(Boolean);
};

const isFixedPhoneValidForZone = (value, zone) => {
    const digits = normalizeDigits(value);
    if (!/^0\d{7,10}$/.test(digits)) return false;
    const allowedPrefixes = extractZonePhonePrefixes(zone);
    if (allowedPrefixes.length === 0) return true;
    return allowedPrefixes.some(prefix => digits.startsWith(prefix));
};

const getFixedPhoneSplitIndex = (digits, allowedPrefixes) => {
    const normalizedPrefixes = (allowedPrefixes ?? [])
        .map(prefix => normalizeDigits(prefix))
        .filter(Boolean);

    if (normalizedPrefixes.length === 0) return 4;

    const exactMatches = normalizedPrefixes.filter(prefix => digits.startsWith(prefix));
    if (exactMatches.length > 0) {
        return Math.max(...exactMatches.map(prefix => prefix.length));
    }

    const candidateMatches = normalizedPrefixes.filter(prefix => prefix.startsWith(digits));
    if (candidateMatches.length === 1) return candidateMatches[0].length;

    const uniqueLengths = [...new Set(normalizedPrefixes.map(prefix => prefix.length))];
    if (uniqueLengths.length === 1) return uniqueLengths[0];

    return 4;
};

const formatFixedPhoneInput = (rawValue, allowedPrefixes) => {
    let digits = normalizeDigits(rawValue).slice(0, 11);
    const splitIndex = getFixedPhoneSplitIndex(digits, allowedPrefixes);
    if (digits.length > splitIndex) {
        digits = `${digits.slice(0, splitIndex)} ${digits.slice(splitIndex)}`;
    }
    return digits;
};

export default function LoginPage() {
    const {signIn} = useAuth();
    const navigate = useNavigate();
    const toast = useToast();

    const [dbZones, setDbZones] = useState([]);
    useEffect(() => {
        getZones().then(r => setDbZones(r.data)).catch(() => {
        });
    }, []);

    useEffect(() => {
        const authExpiredMessage = sessionStorage.getItem("authExpiredMessage");
        if (!authExpiredMessage) return;
        sessionStorage.removeItem("authExpiredMessage");
        toast.error(authExpiredMessage, 5000);
    }, [toast]);

    const [tab, setTab] = useState("login");
    const [prevTab, setPrevTab] = useState(null);
    const [role, setRole] = useState("customer");
    const [form, setForm] = useState({});
    const [username, setUsername] = useState("");
    const [password, setPassword] = useState("");
    const [error, setError] = useState("");
    const [loading, setLoading] = useState(false);

    const switchTab = (next) => {
        if (next === tab) return;
        setPrevTab(tab);
        setTab(next);
        setError("");
        setForm({});
        setUsername("");
        setPassword("");
    };

    const switchRole = (next) => {
        setRole(next);
        setForm({});
        setError("");
        setUsername("");
    };

    const slideDir = prevTab === null ? "" : (tab === "register" ? "slide-left" : "slide-right");

    const setField = (name, val) => setForm(p => ({...p, [name]: val}));

    const handleLogin = async (e) => {
        e.preventDefault();
        setError("");
        setLoading(true);
        try {
            await signIn(username, password, role);
            navigate("/");
        } catch (err) {
            setError(parseError(err));
        } finally {
            setLoading(false);
        }
    };

    const handleRegister = async (e) => {
        e.preventDefault();
        setError("");
        setLoading(true);
        try {
            const payload = {...form, role};

            if (role === "customer" || role === "restaurant") {
                const latitude = Number(payload.latitude);
                const longitude = Number(payload.longitude);
                if (!Number.isFinite(latitude) || !Number.isFinite(longitude)) {
                    setError("Choose an address from the suggestions to set coordinates");
                    setLoading(false);
                    return;
                }
                payload.latitude = latitude;
                payload.longitude = longitude;
            }

            if (role === "restaurant") {
                payload.openingTime = toSqlTime(payload.openingTime);
                payload.closingTime = toSqlTime(payload.closingTime);
                if (!payload.openingTime || !payload.closingTime) {
                    setError("Opening and closing times are required");
                    setLoading(false);
                    return;
                }
            }

            await apiRegister(payload);
            const loginId = role === "restaurant" ? form.vatNumber : form.username;
            await signIn(loginId, form.password, role);
            navigate("/");
        } catch (err) {
            setError(parseError(err));
        } finally {
            setLoading(false);
        }
    };

    const isRegisterFormValid = () => {
        const fields = REGISTER_FIELDS[role] || [];

        for (const field of fields) {
            const val = form[field.name];

            if (!val) return false;

            if (field.name === "vatNumber" && !/^IT\d{11}$/.test(val)) return false;
            if (field.type === "tel" && !/^3\d{2}\s\d{3}\s\d{4}$/.test(val)) return false;
            if (field.type === "tel_fixed") {
                const zone = dbZones.find(z => z.name === form.zoneName);
                if (!isFixedPhoneValidForZone(val, zone)) return false;
            }
            if (field.name === "username" && !/^[a-zA-Z0-9_]{3,30}$/.test(val)) return false;
            if (field.name === "name" && !/^(?=(?:.*[a-zA-Z0-9_]){4,})[a-zA-Z0-9_ ]{1,40}$/.test(val)) return false;
            if ((field.name === "firstName" || field.name === "lastName") && !/^[a-zA-Z]{3,30}$/.test(val)) return false;
            if (field.name === "password" && !/^(?=.*[A-Z])(?=.*[a-z])(?=.*\d).{8,200}$/.test(val)) return false;
        }

        if (role === "customer" || role === "restaurant") {
            const latitude = Number(form.latitude);
            const longitude = Number(form.longitude);
            if (!Number.isFinite(latitude) || !Number.isFinite(longitude)) {
                return false;
            }
        }

        return true;
    };

    const loginField = LOGIN_FIELDS[role];
    const regFields = REGISTER_FIELDS[role] ?? [];
    const selectedZone = dbZones.find(z => z.name === form.zoneName);
    const selectedZonePhonePrefixes = extractZonePhonePrefixes(selectedZone);

    return (
        <div className="login-bg">
            <div className="login-card scale-in">

                <div className="login-brand">
                    {logoSrc ? (
                        <img src={logoSrc} alt="Talaria" className="login-logo-img"/>
                    ) : (
                        <span className="login-logo-fallback">✦</span>
                    )}
                    <h1 className="login-title">Talaria</h1>
                    <p className="login-subtitle">What has been called has already begun to move</p>
                </div>

                <div className="login-tabs">
                    {["login", "register"].map(t => (
                        <button key={t} className={`login-tab ${tab === t ? "active" : ""}`}
                                onClick={() => switchTab(t)}>
                            {t === "login" ? "Sign in" : "Register"}
                        </button>
                    ))}
                    <span className={`tab-pill ${tab === "register" ? "pill-right" : "pill-left"}`}/>
                </div>

                <div className="login-roles stagger">
                    {ROLES.map(r => (
                        <button key={r.value} className={`role-btn fade-in ${role === r.value ? "active" : ""}`}
                                onClick={() => switchRole(r.value)} type="button">
                            <span className="role-icon">{r.icon}</span>
                            <span>{r.label}</span>
                        </button>
                    ))}
                </div>

                <div className="form-slider-outer">
                    <div className={`form-slider-inner ${slideDir}`} key={tab + role}>

                        {tab === "login" && (
                            <form className="login-form" onSubmit={handleLogin}>
                                <div className="form-group fade-in">
                                    <label>{loginField.label}</label>
                                    {role === "restaurant" ? (
                                        <>
                                            <div style={{display: "flex", alignItems: "center", gap: "0.5rem"}}>
                                                <span style={{
                                                    display: "flex",
                                                    alignItems: "center",
                                                    padding: "0 0.85rem",
                                                    border: "1.5px solid var(--secondary-dark)",
                                                    borderRadius: "var(--radius)",
                                                    background: "var(--bg)",
                                                    fontSize: "0.9rem",
                                                    color: "#888",
                                                    whiteSpace: "nowrap",
                                                    fontFamily: "Inter, sans-serif",
                                                    alignSelf: "stretch",
                                                }}>IT</span>
                                                <input
                                                    type="text"
                                                    placeholder="12345678901"
                                                    value={username.replace(/^IT/, "")}
                                                    onChange={e => {
                                                        let val = e.target.value.replace(/\D/g, "").slice(0, 11);
                                                        setUsername(val ? "IT" + val : "");
                                                    }}
                                                    style={{flex: 1}}
                                                    required
                                                />
                                            </div>
                                            {username && !/^IT\d{11}$/.test(username) && (
                                                <p style={{
                                                    color: "var(--danger)",
                                                    fontSize: "0.78rem",
                                                    marginTop: "0.2rem"
                                                }}>
                                                    VAT number must be exactly 11 digits
                                                </p>
                                            )}
                                        </>
                                    ) : (
                                        <input
                                            type="text"
                                            value={username}
                                            onChange={e => setUsername(e.target.value)}
                                            placeholder={loginField.placeholder}
                                            required
                                        />
                                    )}
                                </div>
                                <div className="form-group fade-in" style={{animationDelay: "0.07s"}}>
                                    <label>Password</label>
                                    <input
                                        type="password"
                                        value={password}
                                        onChange={e => setPassword(e.target.value)}
                                        placeholder="••••••••"
                                        required
                                    />
                                </div>
                                {error && <p className="login-error fade-in">{error}</p>}
                                <button
                                    className="btn-primary login-submit fade-in"
                                    style={{animationDelay: "0.12s"}}
                                    disabled={loading || !username || !password || (role === "restaurant" && !/^IT\d{11}$/.test(username))}
                                >
                                    {loading ? "Please wait…" : "Sign in"}
                                </button>
                            </form>
                        )}

                        {tab === "register" && (
                            <form className="login-form" onSubmit={handleRegister}>
                                {regFields.map((f, i) => (
                                    <div className="form-group fade-in" key={f.name}
                                         style={{animationDelay: `${i * 0.06}s`}}>
                                        {f.type === "zone" ? (
                                            <div className="zone-select-wrap">
                                                <label className="autocomplete-label">{f.label}</label>
                                                <select
                                                    className="zone-select"
                                                    value={form[f.name] ?? ""}
                                                    onChange={e => {
                                                        setField(f.name, e.target.value);
                                                        setField("address", "");
                                                        setField("latitude", "");
                                                        setField("longitude", "");
                                                        setField("phone", "");
                                                    }}
                                                    required
                                                >
                                                    <option value="">— Select a city —</option>
                                                    {dbZones.map(z => (
                                                        <option key={z.id} value={z.name}>{z.name}</option>
                                                    ))}
                                                </select>
                                            </div>
                                        ) : f.name === "vatNumber" ? (
                                            <>
                                                <label>{f.label}</label>
                                                <div style={{display: "flex", alignItems: "center", gap: "0.5rem"}}>
                                                    <span style={{
                                                        display: "flex",
                                                        alignItems: "center",
                                                        padding: "0 0.85rem",
                                                        border: "1.5px solid var(--secondary-dark)",
                                                        borderRadius: "var(--radius)",
                                                        background: "var(--bg)",
                                                        fontSize: "0.9rem",
                                                        color: "#888",
                                                        whiteSpace: "nowrap",
                                                        fontFamily: "Inter, sans-serif",
                                                        alignSelf: "stretch",
                                                    }}>IT</span>
                                                    <input
                                                        type="text"
                                                        placeholder="12345678901"
                                                        value={(form[f.name] || "").replace(/^IT/, "")}
                                                        onChange={e => {
                                                            let val = e.target.value.replace(/\D/g, "").slice(0, 11);
                                                            setField(f.name, val ? "IT" + val : "");
                                                        }}
                                                        style={{flex: 1}}
                                                        required
                                                    />
                                                </div>
                                                {form[f.name] && !/^IT\d{11}$/.test(form[f.name]) && (
                                                    <p style={{
                                                        color: "var(--danger)",
                                                        fontSize: "0.78rem",
                                                        marginTop: "0.2rem"
                                                    }}>
                                                        VAT number must be exactly 11 digits
                                                    </p>
                                                )}
                                            </>
                                        ) : f.type === "autocomplete" ? (
                                            <AddressAutocomplete
                                                label={f.label}
                                                value={form[f.name] ?? ""}
                                                onChange={val => {
                                                    setField(f.name, val);
                                                    setField("latitude", "");
                                                    setField("longitude", "");
                                                }}
                                                onSelect={item => {
                                                    const latitude = Number.parseFloat(item.lat);
                                                    const longitude = Number.parseFloat(item.lon);
                                                    if (Number.isFinite(latitude) && Number.isFinite(longitude)) {
                                                        setField("latitude", latitude);
                                                        setField("longitude", longitude);
                                                    }
                                                }}
                                                placeholder={f.placeholder}
                                                cityOnly={false}
                                                cityValue={form.zoneName ?? ""}
                                            />
                                        ) : f.type === "tel" ? (
                                            <>
                                                <label>{f.label}</label>
                                                <div style={{display: "flex", alignItems: "center", gap: "0.5rem"}}>
                                                    <span style={{
                                                        display: "flex",
                                                        alignItems: "center",
                                                        padding: "0 0.85rem",
                                                        border: "1.5px solid var(--secondary-dark)",
                                                        borderRadius: "var(--radius)",
                                                        background: "var(--bg)",
                                                        fontSize: "0.9rem",
                                                        color: "#888",
                                                        whiteSpace: "nowrap",
                                                        fontFamily: "Inter, sans-serif",
                                                        alignSelf: "stretch",
                                                    }}>+39</span>
                                                    <input
                                                        type="tel"
                                                        placeholder="333 123 4567"
                                                        value={form[f.name] ?? ""}
                                                        onChange={e => {
                                                            let val = e.target.value.replace(/\D/g, "");
                                                            if (val.length > 3 && val.length <= 6) {
                                                                val = val.slice(0, 3) + " " + val.slice(3);
                                                            } else if (val.length > 6) {
                                                                val = val.slice(0, 3) + " " + val.slice(3, 6) + " " + val.slice(6, 10);
                                                            }
                                                            setField(f.name, val);
                                                        }}
                                                        style={{flex: 1}}
                                                        required
                                                    />
                                                </div>
                                                {form[f.name] && !/^3\d{2}\s\d{3}\s\d{4}$/.test(form[f.name]) && (
                                                    <p style={{
                                                        color: "var(--danger)",
                                                        fontSize: "0.78rem",
                                                        marginTop: "0.2rem"
                                                    }}>
                                                        Invalid phone number (e.g. 333 123 4567)
                                                    </p>
                                                )}
                                            </>
                                        ) : f.type === "tel_fixed" ? (
                                            <>
                                                <label>{f.label}</label>
                                                <div style={{display: "flex", alignItems: "center", gap: "0.5rem"}}>
                                                    <span style={{
                                                        display: "flex",
                                                        alignItems: "center",
                                                        padding: "0 0.85rem",
                                                        border: "1.5px solid var(--secondary-dark)",
                                                        borderRadius: "var(--radius)",
                                                        background: "var(--bg)",
                                                        fontSize: "0.9rem",
                                                        color: "#888",
                                                        whiteSpace: "nowrap",
                                                        fontFamily: "Inter, sans-serif",
                                                        alignSelf: "stretch",
                                                    }}>+39</span>
                                                    <input
                                                        type="tel"
                                                        placeholder={selectedZonePhonePrefixes[0] ? `${selectedZonePhonePrefixes[0]} 123456` : "0583 123456"}
                                                        value={form[f.name] ?? ""}
                                                        onChange={e => {
                                                            const val = formatFixedPhoneInput(e.target.value, selectedZonePhonePrefixes);
                                                            setField(f.name, val);
                                                        }}
                                                        style={{flex: 1}}
                                                        required
                                                    />
                                                </div>
                                                {selectedZonePhonePrefixes.length > 0 && (
                                                    <p style={{
                                                        color: "#888",
                                                        fontSize: "0.78rem",
                                                        marginTop: "0.2rem"
                                                    }}>
                                                        Allowed prefixes
                                                        for {form.zoneName}: {selectedZonePhonePrefixes.join(", ")}
                                                    </p>
                                                )}
                                                {form[f.name] && !isFixedPhoneValidForZone(form[f.name], selectedZone) && (
                                                    <p style={{
                                                        color: "var(--danger)",
                                                        fontSize: "0.78rem",
                                                        marginTop: "0.2rem"
                                                    }}>
                                                        Invalid fixed phone number for the selected city
                                                    </p>
                                                )}
                                            </>
                                        ) : (
                                            <>
                                                <label>{f.label}</label>
                                                <input
                                                    type={f.type}
                                                    placeholder={f.placeholder}
                                                    value={form[f.name] ?? ""}
                                                    onChange={e => setField(f.name, e.target.value)}
                                                    required
                                                />
                                                {f.name === "username" && form[f.name] && !/^[a-zA-Z0-9_]{3,30}$/.test(form[f.name]) && (
                                                    <p style={{
                                                        color: "var(--danger)",
                                                        fontSize: "0.78rem",
                                                        marginTop: "0.2rem"
                                                    }}>
                                                        3-30 characters (letters, numbers, underscores)
                                                    </p>
                                                )}
                                                {f.name === "name" && form[f.name] && !/^(?=(?:.*[a-zA-Z0-9_]){4,})[a-zA-Z0-9_ ]{1,40}$/.test(form[f.name]) && (
                                                    <p style={{
                                                        color: "var(--danger)",
                                                        fontSize: "0.78rem",
                                                        marginTop: "0.2rem"
                                                    }}>
                                                        4-40 characters (letters, numbers, spaces, underscores)
                                                    </p>
                                                )}
                                                {(f.name === "firstName" || f.name === "lastName") && form[f.name] && !/^[a-zA-Z]{3,30}$/.test(form[f.name]) && (
                                                    <p style={{
                                                        color: "var(--danger)",
                                                        fontSize: "0.78rem",
                                                        marginTop: "0.2rem"
                                                    }}>
                                                        3-30 characters, letters only
                                                    </p>
                                                )}
                                                {f.name === "password" && form[f.name] && !/^(?=.*[A-Z])(?=.*[a-z])(?=.*\d).{8,200}$/.test(form[f.name]) && (
                                                    <p style={{
                                                        color: "var(--danger)",
                                                        fontSize: "0.78rem",
                                                        marginTop: "0.2rem"
                                                    }}>
                                                        8-200 characters, at least one uppercase, one lowercase, and one
                                                        number
                                                    </p>
                                                )}
                                            </>
                                        )}
                                    </div>
                                ))}
                                {error && <p className="login-error fade-in">{error}</p>}
                                <button
                                    className="btn-primary login-submit fade-in"
                                    style={{animationDelay: `${regFields.length * 0.06}s`}}
                                    disabled={loading || !isRegisterFormValid()}
                                >
                                    {loading ? "Please wait…" : "Create account"}
                                </button>
                            </form>
                        )}

                    </div>
                </div>
            </div>
        </div>
    );
}