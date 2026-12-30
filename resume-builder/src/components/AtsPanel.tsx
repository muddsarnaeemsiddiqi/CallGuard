"use client";

import { ResumeData } from "@/types/resume";
import { atsScore } from "@/lib/ats";

type Props = { data: ResumeData };

export default function AtsPanel({ data }: Props) {
  const { score, checks } = atsScore(data);
  const color = score >= 80 ? "text-green-600" : score >= 60 ? "text-yellow-600" : "text-red-600";
  return (
    <div className="space-y-4">
      <div className="flex items-center gap-4">
        <div className={`text-5xl font-bold ${color}`}>{score}</div>
        <div>
          <div className="font-semibold">ATS Score</div>
          <div className="text-sm text-gray-500">out of 100</div>
        </div>
      </div>
      <ul className="space-y-2">
        {checks.map((c, i) => (
          <li key={i} className="border rounded p-2 text-sm">
            <div className="flex items-center gap-2">
              <span className={c.status === "pass" ? "text-green-600" : c.status === "warn" ? "text-yellow-600" : "text-red-600"}>
                {c.status === "pass" ? "✓" : c.status === "warn" ? "!" : "✗"}
              </span>
              <span className="font-medium">{c.label}</span>
            </div>
            <div className="text-gray-500 ml-6">{c.tip}</div>
          </li>
        ))}
      </ul>
    </div>
  );
}