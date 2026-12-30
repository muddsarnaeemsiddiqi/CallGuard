"use client";

import { useState } from "react";
import { ResumeData } from "@/types/resume";
import { jobMatch, resumeToText } from "@/lib/jobMatch";

type Props = { data: ResumeData };

export default function JobMatchPanel({ data }: Props) {
  const [job, setJob] = useState("");
  const result = job.trim() ? jobMatch(resumeToText(data), job) : null;

  return (
    <div className="space-y-3">
      <p className="text-sm text-gray-600">Paste a job description to see keyword match.</p>
      <textarea
        className="input w-full"
        rows={6}
        placeholder="Paste job description here..."
        value={job}
        onChange={(e) => setJob(e.target.value)}
      />
      {result && (
        <div className="space-y-3">
          <div className="flex items-center gap-3">
            <div className="text-3xl font-bold text-blue-600">{result.score}%</div>
            <div className="text-sm text-gray-500">{result.matched.length} of {result.total} keywords matched</div>
          </div>
          {result.missing.length > 0 && (
            <div>
              <div className="text-sm font-semibold mb-1">Missing keywords</div>
              <div className="flex flex-wrap gap-1">
                {result.missing.map((k) => (
                  <span key={k} className="bg-red-50 text-red-600 border border-red-200 rounded px-2 py-0.5 text-xs">{k}</span>
                ))}
              </div>
            </div>
          )}
          {result.matched.length > 0 && (
            <div>
              <div className="text-sm font-semibold mb-1">Matched</div>
              <div className="flex flex-wrap gap-1">
                {result.matched.map((k) => (
                  <span key={k} className="bg-green-50 text-green-700 border border-green-200 rounded px-2 py-0.5 text-xs">{k}</span>
                ))}
              </div>
            </div>
          )}
        </div>
      )}
    </div>
  );
}