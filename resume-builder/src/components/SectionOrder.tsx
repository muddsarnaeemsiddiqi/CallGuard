"use client";

import { DEFAULT_SECTIONS, ResumeData, SECTION_LABELS } from "@/types/resume";

type Props = {
  data: ResumeData;
  onChange: (data: ResumeData) => void;
};

export default function SectionOrder({ data, onChange }: Props) {
  const sections = data.sections && data.sections.length ? data.sections : DEFAULT_SECTIONS;
  const hidden = data.hidden || [];

  const move = (idx: number, dir: -1 | 1) => {
    const next = [...sections];
    const ni = idx + dir;
    if (ni < 0 || ni >= next.length) return;
    [next[idx], next[ni]] = [next[ni], next[idx]];
    onChange({ ...data, sections: next });
  };

  const toggle = (key: string) => {
    const isHidden = hidden.includes(key);
    const newHidden = isHidden ? hidden.filter((h) => h !== key) : [...hidden, key];
    onChange({ ...data, hidden: newHidden });
  };

  return (
    <div className="space-y-1">
      <h3 className="font-semibold mb-2 text-sm">Sections (order & visibility)</h3>
      {sections.map((key, idx) => (
        <div key={key} className="flex items-center gap-2 text-sm border rounded px-2 py-1">
          <span className="flex-1">{SECTION_LABELS[key]}</span>
          <button onClick={() => move(idx, -1)} className="px-1" title="up">↑</button>
          <button onClick={() => move(idx, 1)} className="px-1" title="down">↓</button>
          <button onClick={() => toggle(key)} className="px-1" title="toggle">
            {hidden.includes(key) ? "Show" : "Hide"}
          </button>
        </div>
      ))}
    </div>
  );
}