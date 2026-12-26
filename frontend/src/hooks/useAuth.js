import { useCallback, useEffect, useState } from "react";
import { fetchCurrentUser, logoutUser } from "../api/authApi.js";
import { API_BASE_URL } from "../api/client.js";

const useAuth = () => {
  const [user, setUser] = useState(null);
  const [loading, setLoading] = useState(true);
  const [sessionNotice, setSessionNotice] = useState(null);

  useEffect(() => {
    let cancelled = false;

    const initAuth = async () => {
      try {
        const data = await fetchCurrentUser();
        if (!cancelled) {
          setUser(data);
          setSessionNotice(null);
        }
      } catch {
        if (!cancelled) setUser(null);
      } finally {
        if (!cancelled) setLoading(false);
      }
    };

    const handleUnauthorized = () => {
      if (!cancelled) {
        setUser(null);
        setSessionNotice("Phiên đăng nhập đã hết hạn hoặc bị thu hồi. Vui lòng đăng nhập lại.");
      }
    };

    window.addEventListener("docuflow:unauthorized", handleUnauthorized);
    void initAuth();

    return () => {
      cancelled = true;
      window.removeEventListener("docuflow:unauthorized", handleUnauthorized);
    };
  }, []);

  const loginWithGoogle = useCallback(() => {
    window.location.href = `${API_BASE_URL}/oauth2/authorization/google`;
  }, []);

  const loginWithGithub = useCallback(() => {
    window.location.href = `${API_BASE_URL}/oauth2/authorization/github`;
  }, []);

  const logout = useCallback(async () => {
    try {
      await logoutUser();
    } finally {
      setUser(null);
      setSessionNotice(null);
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

  return {
    user,
    loading,
    sessionNotice,
    loginWithGoogle,
    loginWithGithub,
    logout,
    refreshUser,
  };
};

export default useAuth;
