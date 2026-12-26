import api from "./client.js";

export const fetchCurrentUser = () => api.get("/api/auth/me");

export const logoutUser = () => api.post("/api/auth/logout");
