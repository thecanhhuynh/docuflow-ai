import {useCallback, useEffect, useState} from "react";
import {createJob, deleteJob, fetchJobs, fetchJobStats} from "../api/jobApi.js";

const useJobPolling = ({enabled = false, intervalMs = 1000} = {}) =>{
    const [jobs, setJobs] = useState([]);
    const [stats, setStats] = useState(null);
    const [error, setError] = useState(null);
    const [submitting, setSubmitting] = useState(false);
    const [pollCount, setPollCount] = useState(0);

    const loadData = useCallback(async () => {
        try{
            const [jobsPage, statsData] = await Promise
                .all([
                    fetchJobs({page: 0,size: 50}),
                    fetchJobStats()
                ]);
            setJobs(jobsPage.content || []);
            setStats(statsData);
            setPollCount((c) => c + 1);
            setError(null);
        }catch (err){
            setError(err.message);
        }
    }, [])

    useEffect(() => {
        if (!enabled) return;
        let cancelled = false;

        const poll = async () =>{
            try {
                const [jobsPage, statsData] = await Promise.all([
                    fetchJobs({ page: 0, size: 50 }),
                    fetchJobStats(),
                ]);
                if (!cancelled) {
                    setJobs(jobsPage.content || []);
                    setStats(statsData);
                    setPollCount((c) => c + 1);
                    setError(null);
                }
            } catch (err) {
                if (!cancelled) setError(err.message);
            }
        }

        void poll();
        const timerId = setInterval(() => void poll(), intervalMs);

        return () => {
            cancelled = true;
            clearInterval(timerId);
        };
    }, [enabled, intervalMs])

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

    return { jobs, stats, error, submitting, pollCount,
        submitJob, removeJob, generateSampleJobs, refresh: loadData };

}

export default useJobPolling;