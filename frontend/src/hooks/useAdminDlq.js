import { useCallback, useEffect, useState } from "react";
import { fetchAdminDlq, requeueDlqJob } from "../api/jobApi.js";

const useAdminDlq = ({ enabled = false } = {}) => {
  const [failedJobs, setFailedJobs] = useState([]);
  const [loading, setLoading] = useState(enabled);
  const [requeuingId, setRequeuingId] = useState(null);
  const [error, setError] = useState(null);

  const loadDlq = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const data = await fetchAdminDlq();
      setFailedJobs(Array.isArray(data) ? data : []);
    } catch (err) {
      setError(err.message || "Không thể tải danh sách DLQ");
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    if (!enabled) return;
    let cancelled = false;

    const initDlq = async () => {
      try {
        const data = await fetchAdminDlq();
        if (!cancelled) {
          setFailedJobs(Array.isArray(data) ? data : []);
          setError(null);
        }
      } catch (err) {
        if (!cancelled) {
          setError(err.message || "Không thể tải danh sách DLQ");
        }
      } finally {
        if (!cancelled) {
          setLoading(false);
        }
      }
    };

    void initDlq();
    return () => {
      cancelled = true;
    };
  }, [enabled]);

  const requeueJob = useCallback(async (jobId) => {
    setRequeuingId(jobId);
    setError(null);
    try {
      await requeueDlqJob(jobId);
      setFailedJobs((prev) => prev.filter((job) => job.id !== jobId));
    } catch (err) {
      setError(err.message || "Re-queue thất bại");
    } finally {
      setRequeuingId(null);
    }
  }, []);

  return { failedJobs, loading, requeuingId, error, refreshDlq: loadDlq, requeueJob };
};

export default useAdminDlq;
