import axios from "axios";

export const API_BASE_URL = import.meta.env.VITE_API_BASE_URL ?? "";

const api = axios.create({
  baseURL: API_BASE_URL,
  withCredentials: true,
  headers: {
    "Content-Type": "application/json",
  },
});

api.interceptors.response.use(
  (response) => response.data,
  (error) => {
    const status = error.response?.status;
    const code = error.response?.data?.error;
    const message = error.response?.data?.message || error.message || "Lỗi kết nối máy chủ";
    const requestUrl = error.config?.url || "";

    if (status === 401 && !requestUrl.includes("/api/auth/me")) {
      window.dispatchEvent(new CustomEvent("docuflow:unauthorized", { detail: { message } }));
    }

    const err = new Error(message);
    err.status = status;
    err.code = code;
    err.path = error.response?.data?.path;
    return Promise.reject(err);
  }
);

export default api;
