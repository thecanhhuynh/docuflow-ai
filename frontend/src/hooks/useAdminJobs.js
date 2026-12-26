import { useCallback, useEffect, useState } from "react";
import { Client } from "@stomp/stompjs";
import { API_BASE_URL } from "../api/client.js";
import { fetchAdminJobs } from "../api/adminApi.js";
import { deleteJob } from "../api/jobApi.js";
import { formatApiError } from "../utils/validation.js";

const useAdminJobs = ({ enabled = false, page = 0 } = {}) => {
  const [jobs, setJobs] = useState([]);
  const [pageSize, setPageSize] = useState(0);
  const [totalElements, setTotalElements] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [loading, setLoading] = useState(enabled);
  const [error, setError] = useState(null);
  const [deletingId, setDeletingId] = useState(null);
  const [liveStats, setLiveStats] = useState({ activeJobs: 0, timestamp: null });
  const [wsConnected, setWsConnected] = useState(false);

  const loadJobs = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const data = await fetchAdminJobs({ page });
      setJobs(data.content || []);
      setPageSize(data.size ?? (data.content?.length || 0));
      setTotalElements(data.totalElements ?? (data.content?.length || 0));
      setTotalPages(data.totalPages ?? 1);
    } catch (err) {
      setError(formatApiError(err));
    } finally {
      setLoading(false);
    }
  }, [page]);

  useEffect(() => {
    if (!enabled) return;
    let cancelled = false;

    const initLoad = async () => {
      try {
        const data = await fetchAdminJobs({ page });
        if (!cancelled) {
          setJobs(data.content || []);
          setPageSize(data.size ?? (data.content?.length || 0));
          setTotalElements(data.totalElements ?? (data.content?.length || 0));
          setTotalPages(data.totalPages ?? 1);
          setError(null);
        }
      } catch (err) {
        if (!cancelled) setError(formatApiError(err));
      } finally {
        if (!cancelled) setLoading(false);
      }
    };

    void initLoad();
    return () => {
      cancelled = true;
    };
  }, [enabled, page]);

  // Subscribe real-time system stats from /topic/admin-stats
  useEffect(() => {
    if (!enabled) return;
    let cancelled = false;

    const base = API_BASE_URL || window.location.origin;
    const brokerURL = `${base.replace(/^http/, "ws")}/ws`;

    const client = new Client({
      brokerURL,
      reconnectDelay: 5000,
      onConnect: () => {
        if (!cancelled) setWsConnected(true);
        client.subscribe("/topic/admin-stats", (message) => {
          if (cancelled) return;
          try {
            const payload = JSON.parse(message.body);
            setLiveStats({
              activeJobs: payload.activeJobs ?? 0,
              timestamp: payload.timestamp || null,
            });
          } catch {
            // ignore malformed frame
          }
        });
      },
      onDisconnect: () => {
        if (!cancelled) setWsConnected(false);
      },
      onWebSocketClose: () => {
        if (!cancelled) setWsConnected(false);
      },
    });
    client.activate();

    return () => {
      cancelled = true;
      void client.deactivate();
    };
  }, [enabled]);

  const removeJob = useCallback(
    async (jobId) => {
      setDeletingId(jobId);
      try {
        await deleteJob(jobId);
        setJobs((prev) => prev.filter((j) => j.id !== jobId));
        await loadJobs();
      } finally {
        setDeletingId(null);
      }
    },
    [loadJobs]
  );

  return {
    jobs,
    pageSize,
    totalElements,
    totalPages,
    loading,
    error,
    deletingId,
    liveStats,
    wsConnected,
    refresh: loadJobs,
    removeJob,
  };
};

export default useAdminJobs;
