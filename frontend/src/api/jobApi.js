import api from "./client.js";


export const fetchCurrentUser = () => api.get("/api/auth/me");

export const logoutUser = () => api.post("/api/auth/logout");

export const fetchJobs = ({status, page = 0, size = 50} = {}) =>{
    const params = {page, size};
    if (status){
        params.status = status;
    }
    return api.get("/api/jobs", {params});
}

export const createJob = ({ fileName, rawContent, jobType }) =>
    api.post("/api/jobs", { fileName, rawContent, jobType });

export const deleteJob = (jobId) => api.delete(`/api/jobs/${jobId}`);

export const fetchJobStats = () => api.get("/api/jobs/stats");

export const fetchAdminDlq = () => api.get("/api/admin/dlq");

export const requeueDlqJob = (jobId) => api.post(`/api/admin/dlq/${jobId}/requeue`);