import axios from "axios";

export const API_BASE_URL = import.meta.env.VITE_API_BASE_URL ?? "";

const api = axios.create({
    baseURL: API_BASE_URL,
    withCredentials: true,
    headers:{
        "Content-Type": "application/json"
    }

})

api.interceptors.response.use(
    (response) =>{
        return response.data
    },
    (error) =>{
        const message = error.response?.data?.message || error.message;
        let err = new Error(message);
        err.status = error.response?.status;
        return Promise.reject(err);
    }
)

export default api;