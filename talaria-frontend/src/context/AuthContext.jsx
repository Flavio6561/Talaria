import {createContext, useCallback, useContext, useMemo, useState} from "react";
import {getProfile, login as apiLogin} from "../api/api";

const AuthContext = createContext(null);

const toStoredNumber = (key) => {
    const value = localStorage.getItem(key);
    if (value === null || value === "") return null;
    const parsed = Number(value);
    return Number.isFinite(parsed) ? parsed : null;
};

const persistProfilePosition = ({latitude, longitude, radiusMeters}) => {
    if (Number.isFinite(Number(latitude))) localStorage.setItem("profileLatitude", String(latitude));
    if (Number.isFinite(Number(longitude))) localStorage.setItem("profileLongitude", String(longitude));
    if (Number.isFinite(Number(radiusMeters))) localStorage.setItem("profileRadiusMeters", String(radiusMeters));
};

export function AuthProvider({children}) {
    const [user, setUser] = useState(() => {
        const token = localStorage.getItem("token");
        const role = localStorage.getItem("role");
        const username = localStorage.getItem("username") ?? localStorage.getItem("name");
        const zoneName = localStorage.getItem("zoneName") ?? "";
        const address = localStorage.getItem("address") ?? "";
        const balance = parseFloat(localStorage.getItem("balance") ?? "0");
        const name = localStorage.getItem("name") ?? "";
        const vatNumber = localStorage.getItem("vatNumber") ?? "";
        const openingTime = localStorage.getItem("openingTime") ?? "";
        const closingTime = localStorage.getItem("closingTime") ?? "";
        const id = parseInt(localStorage.getItem("id") ?? "0") || null;
        const latitude = toStoredNumber("profileLatitude");
        const longitude = toStoredNumber("profileLongitude");
        const radiusMeters = toStoredNumber("profileRadiusMeters");

        return token ? {
            token,
            role,
            username,
            zoneName,
            address,
            balance,
            name,
            vatNumber,
            openingTime,
            closingTime,
            id,
            latitude,
            longitude,
            radiusMeters,
        } : null;
    });

    const signIn = useCallback(async (username, password, role) => {
        const loginRes = await apiLogin(username, password, role);
        const token = loginRes.data.token;
        const resolvedUsername = loginRes.data.username ?? username;
        const resolvedName = loginRes.data.name ?? "";
        const resolvedVatNumber = loginRes.data.vatNumber ?? (role === "restaurant" ? username : "");
        const balance = parseFloat(loginRes.data.balance ?? 0);

        localStorage.setItem("token", token);
        localStorage.setItem("role", role);
        localStorage.setItem("username", resolvedUsername);
        localStorage.setItem("name", resolvedName);
        localStorage.setItem("vatNumber", resolvedVatNumber);
        localStorage.setItem("balance", String(balance));

        let zoneName = loginRes.data.zoneName ?? "";
        let address = loginRes.data.address ?? "";
        let name = resolvedName;
        let vatNumber = resolvedVatNumber;
        let openingTime = "";
        let closingTime = "";
        let id = null;
        let latitude = null;
        let longitude = null;
        let radiusMeters = null;

        try {
            const profileRes = await getProfile();
            const profile = profileRes.data;
            zoneName = profile.zoneName ?? zoneName;
            address = profile.address ?? address;
            name = profile.name ?? name;
            vatNumber = profile.vatNumber ?? vatNumber;
            openingTime = profile.openingTime ?? "";
            closingTime = profile.closingTime ?? "";
            id = profile.id ?? null;
            latitude = profile.latitude ?? null;
            longitude = profile.longitude ?? null;
            radiusMeters = profile.radiusMeters ?? null;
            persistProfilePosition({latitude, longitude, radiusMeters});
            if (profile.balance !== undefined)
                localStorage.setItem("balance", String(profile.balance));
        } catch {
            // ignore profile fetch errors after successful login
        }

        localStorage.setItem("zoneName", zoneName);
        localStorage.setItem("zona", zoneName);
        localStorage.setItem("address", address);
        localStorage.setItem("name", name);
        localStorage.setItem("vatNumber", vatNumber);
        localStorage.setItem("openingTime", openingTime);
        localStorage.setItem("closingTime", closingTime);
        localStorage.setItem("id", String(id));
        persistProfilePosition({latitude, longitude, radiusMeters});

        const newUser = {
            token, role,
            username: resolvedUsername,
            name, vatNumber, zoneName, address,
            openingTime, closingTime,
            balance: parseFloat(localStorage.getItem("balance") ?? "0"),
            id,
            latitude,
            longitude,
            radiusMeters,
        };
        setUser(newUser);
        return newUser;
    }, []);

    const refreshBalance = useCallback(async () => {
        try {
            const res = await getProfile();
            const {
                balance,
                zoneName,
                address,
                name,
                vatNumber,
                openingTime,
                closingTime,
                latitude,
                longitude,
                radiusMeters
            } = res.data;
            if (balance !== undefined) localStorage.setItem("balance", String(balance));
            if (zoneName) {
                localStorage.setItem("zoneName", zoneName);
                localStorage.setItem("zona", zoneName);
            }
            if (address) localStorage.setItem("address", address);
            if (name !== undefined) localStorage.setItem("name", name ?? "");
            if (vatNumber !== undefined) localStorage.setItem("vatNumber", vatNumber ?? "");
            if (openingTime !== undefined) localStorage.setItem("openingTime", openingTime ?? "");
            if (closingTime !== undefined) localStorage.setItem("closingTime", closingTime ?? "");
            persistProfilePosition({latitude, longitude, radiusMeters});

            setUser((prev) =>
                prev ? {
                    ...prev,
                    balance: balance ?? prev.balance,
                    zoneName: zoneName ?? prev.zoneName,
                    address: address ?? prev.address,
                    name: name ?? prev.name,
                    vatNumber: vatNumber ?? prev.vatNumber,
                    openingTime: openingTime ?? prev.openingTime,
                    closingTime: closingTime ?? prev.closingTime,
                    latitude: latitude ?? prev.latitude,
                    longitude: longitude ?? prev.longitude,
                    radiusMeters: radiusMeters ?? prev.radiusMeters,
                } : prev
            );
        } catch {
            // ignore refresh errors in UI
        }
    }, []);

    const signOut = useCallback(() => {
        localStorage.clear();
        setUser(null);
    }, []);

    const authValue = useMemo(
        () => ({user, signIn, signOut, refreshBalance}),
        [user, signIn, signOut, refreshBalance]
    );

    return (
        <AuthContext.Provider value={authValue}>
            {children}
        </AuthContext.Provider>
    );
}

export const useAuth = () => useContext(AuthContext);