import api from "./client.js";

export const fetchAdminJobs = ({ page = 0 } = {}) =>
  api.get("/api/admin/jobs", { params: { page } });

export const fetchAdminDlq = () => api.get("/api/admin/dlq");

export const requeueDlqJob = (jobId) => api.post(`/api/admin/dlq/${jobId}/requeue`);
