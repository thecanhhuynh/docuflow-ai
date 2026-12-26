import { useCallback, useEffect, useState } from "react";
import { fetchAdminDlq, requeueDlqJob } from "../api/adminApi.js";
import { formatApiError } from "../utils/validation.js";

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
      setError(formatApiError(err));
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
          setError(formatApiError(err));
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
      const updated = await requeueDlqJob(jobId);
      setFailedJobs((prev) => prev.filter((job) => job.id !== jobId));
      return updated;
    } catch (err) {
      const msg = formatApiError(err);
      setError(msg);
      throw new Error(msg, { cause: err });
    } finally {
      setRequeuingId(null);
    }
  }, []);

  return { failedJobs, loading, requeuingId, error, refreshDlq: loadDlq, requeueJob };
};

export default useAdminDlq;
