import { useCallback, useEffect, useState } from "react";
import { Client } from "@stomp/stompjs";
import { API_BASE_URL } from "../api/client.js";
import {createJob, deleteJob, fetchJobs, fetchJobStats} from "../api/jobApi.js";

const useJobSocket = ({enabled = false} = {}) => {
    const [jobs, setJobs] = useState([]);
    const [stats, setStats] = useState(null);
    const [error, setError] = useState(null);
    const [submitting, setSubmitting] = useState(false);
    const [wsConnected, setWsConnected] = useState(false);
    const [wsEventCount, setWsEventCount] = useState(0);

    const loadData = useCallback(async () => {
        try{
            const [jobsPage, statsData] = await Promise.all([
                fetchJobs({page: 0, size: 50}),
                fetchJobStats()
            ])
            setJobs(jobsPage.content || []);
            setStats(statsData);
            setError(null);
        }catch (err){
            setError(err.message);
        }
    }, [])

    const submitJob = useCallback(async  (payload) =>{
        setSubmitting(true);
        setError(null);
        try{
            const created = await createJob(payload);
            await loadData();
            return created;
        }catch (err) {
            setError(err.message);
            throw err;
        }finally {
            setSubmitting(false);
        }
    }, [loadData])

    const removeJob = useCallback(async (jobId) => {
        try {
            await deleteJob(jobId);
            setJobs((prev) => prev.filter((j) => j.id !== jobId));
            await loadData();
        } catch (err) {
            setError(err.message);
        }
    }, [loadData]);

    const generateSampleJobs = useCallback(async (count = 5) => {
        setSubmitting(true);
        setError(null);
        const types = ["CV_SCORING", "CONTRACT_AUDIT", "INVOICE_OCR"];
        const samples = Array.from({ length: count }, (_, i) => {
            const jobType = types[i % types.length];
            return {
                fileName: `sample_${jobType.toLowerCase()}_${i + 1}.pdf`,
                rawContent: `Sample document #${i + 1} for ${jobType}: Java Spring Boot React Docker SQL experience and contract terms with VAT invoice total.`,
                jobType,
            };
        });

        try {
            const results = await Promise.allSettled(samples.map((s) => createJob(s)));
            const firstRejected = results.find((r) => r.status === "rejected");
            if (firstRejected) {
                setError(firstRejected.reason?.message || "Some sample jobs failed");
            }
            await loadData();
        } finally {
            setSubmitting(false);
        }
    }, [loadData]);

    useEffect(() => {
        if (!enabled) return;
        let cancelled = false;

        const initLoad = async () => {
            try{
                const [jobsPage, statsData] = await Promise.all([
                    fetchJobs({ page: 0, size: 50 }),
                    fetchJobStats(),
                ]);
                if (!cancelled){
                    setJobs(jobsPage.content || []);
                    setStats(statsData);
                    setError(null);
                }
            }catch (err){
                if (!cancelled) setError(err.message)
            }
        }

        void initLoad();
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

                    setWsEventCount((c) => c + 1);
                    setJobs((prev) =>
                        prev.map((j) => j.id === event.jobId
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
                                            summary: event.summary
                                        } : j.report
                            } : j
                        )
                    );

                    if (event.status === "COMPLETED" || event.status === "FAILED") {
                        void fetchJobStats().then((s) => {
                            if (!cancelled) setStats(s);
                        })
                    }
                })
            },
            onDisconnect: () => {
                if (!cancelled) setWsConnected(false);
            },
            onWebSocketClose: () => {
                if (!cancelled) setWsConnected(false);
            }
        })
        client.activate();

        return () => {
            cancelled = true;
            setWsConnected(false);
            void client.deactivate()
        }
    }, [enabled])
    return { jobs, stats, error, submitting, wsConnected,
        wsEventCount, submitJob, removeJob, generateSampleJobs, refresh: loadData };
}

export default useJobSocket;