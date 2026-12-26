import { useCallback, useEffect, useState } from "react";
import { Client } from "@stomp/stompjs";
import { API_BASE_URL } from "../api/client.js";
import { createJob, deleteJob, fetchJobs, fetchJobStats } from "../api/jobApi.js";
import { formatApiError } from "../utils/validation.js";

const useJobSocket = ({ enabled = false, page = 0, statusFilter = "ALL" } = {}) => {
  const [jobs, setJobs] = useState([]);
  const [pageSize, setPageSize] = useState(0);
  const [totalElements, setTotalElements] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [stats, setStats] = useState(null);
  const [loading, setLoading] = useState(enabled);
  const [error, setError] = useState(null);
  const [submitting, setSubmitting] = useState(false);
  const [wsConnected, setWsConnected] = useState(false);

  const serverStatus =
    statusFilter === "ALL" || statusFilter === "IN_PROGRESS" ? undefined : statusFilter;

  const loadData = useCallback(async () => {
    setLoading(true);
    try {
      const [jobsPage, statsData] = await Promise.all([
        fetchJobs({ status: serverStatus, page }),
        fetchJobStats(),
      ]);
      setJobs(jobsPage.content || []);
      setPageSize(jobsPage.size ?? (jobsPage.content?.length || 0));
      setTotalElements(jobsPage.totalElements ?? (jobsPage.content?.length || 0));
      setTotalPages(jobsPage.totalPages ?? 1);
      setStats(statsData);
      setError(null);
    } catch (err) {
      setError(formatApiError(err));
    } finally {
      setLoading(false);
    }
  }, [serverStatus, page]);

  const submitJob = useCallback(
    async (payload) => {
      setSubmitting(true);
      setError(null);
      try {
        const created = await createJob(payload);
        await loadData();
        return created;
      } catch (err) {
        const msg = formatApiError(err);
        setError(msg);
        const wrapped = new Error(msg);
        wrapped.status = err.status;
        throw wrapped;
      } finally {
        setSubmitting(false);
      }
    },
    [loadData]
  );

  const removeJob = useCallback(
    async (jobId) => {
      await deleteJob(jobId);
      setJobs((prev) => prev.filter((j) => j.id !== jobId));
      await loadData();
    },
    [loadData]
  );

  useEffect(() => {
    if (!enabled) return;
    let cancelled = false;

    const initLoad = async () => {
      try {
        const [jobsPage, statsData] = await Promise.all([
          fetchJobs({ status: serverStatus, page }),
          fetchJobStats(),
        ]);
        if (!cancelled) {
          setJobs(jobsPage.content || []);
          setPageSize(jobsPage.size ?? (jobsPage.content?.length || 0));
          setTotalElements(jobsPage.totalElements ?? (jobsPage.content?.length || 0));
          setTotalPages(jobsPage.totalPages ?? 1);
          setStats(statsData);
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
  }, [enabled, serverStatus, page]);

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
        client.subscribe("/user/queue/job-progress", (message) => {
          const event = JSON.parse(message.body);
          if (cancelled) return;

          setJobs((prev) =>
            prev.map((j) =>
              j.id === event.jobId
                ? {
                    ...j,
                    status: event.status,
                    progress: event.progress,
                    errorMessage: event.errorMessage ?? j.errorMessage,
                    report:
                      event.score != null
                        ? {
                            ...j.report,
                            score: event.score,
                            summary: event.summary,
                          }
                        : j.report,
                  }
                : j
            )
          );

          if (event.status === "COMPLETED" || event.status === "FAILED") {
            void fetchJobStats().then((s) => {
              if (!cancelled) setStats(s);
            });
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

  return {
    jobs,
    pageSize,
    totalElements,
    totalPages,
    stats,
    loading,
    error,
    submitting,
    wsConnected,
    submitJob,
    removeJob,
    refresh: loadData,
  };
};

export default useJobSocket;
