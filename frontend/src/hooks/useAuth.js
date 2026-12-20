import {useCallback, useEffect, useState} from "react";
import {fetchCurrentUser, logoutUser} from "../api/jobApi.js";
import {API_BASE_URL} from "../api/client.js";

const useAuth = () => {
    const [user, setUser] = useState(null);
    const [loading, setLoading] = useState(true);

    useEffect(() => {
        let cancelled = false;

        const initAuth = async () => {
            try {
                const data = await fetchCurrentUser();
                if (!cancelled) setUser(data);
            } catch {
                if (!cancelled) setUser(null);
            } finally {
                if (!cancelled) setLoading(false);
            }
        };

        void initAuth();
        return () => {
            cancelled = true;
        };
    }, []);

    const loginWithGoogle = useCallback(() => {
        window.location.href = `${API_BASE_URL}/oauth2/authorization/google`;
    }, []);

    const loginWithGithub = useCallback(() => {
        window.location.href = `${API_BASE_URL}/oauth2/authorization/github`;
    }, []);

    const logout = useCallback(async () =>{
        try{
            await logoutUser();
        }finally {
            setUser(null);
        }
    }, []);

    const refreshUser = useCallback(async () => {
        try {
            const data = await fetchCurrentUser();
            setUser(data);
        } catch {
            setUser(null);
        }
    }, []);
    return {user, loading, loginWithGoogle, loginWithGithub, logout, refreshUser}
}

export default useAuth;