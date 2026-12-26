import api from "./client.js";
export { fetchCurrentUser, logoutUser } from "./authApi.js";
export { fetchAdminJobs, fetchAdminDlq, requeueDlqJob } from "./adminApi.js";

export const fetchJobs = ({ status, page = 0 } = {}) => {
  const params = { page };
  if (status && status !== "ALL") {
    params.status = status;
  }
  return api.get("/api/jobs", { params });
};

export const fetchJobDetail = (jobId) => api.get(`/api/jobs/${jobId}`);

export const createJob = ({ fileName, rawContent, jobType }) =>
  api.post("/api/jobs", { fileName, rawContent, jobType });

export const deleteJob = (jobId) => api.delete(`/api/jobs/${jobId}`);

export const fetchJobStats = () => api.get("/api/jobs/stats");
