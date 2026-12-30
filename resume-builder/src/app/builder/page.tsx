"use client";

import { useEffect, useState } from "react";
import ResumeForm from "@/components/ResumeForm";
import ResumePreview from "@/components/ResumePreview";
import SectionOrder from "@/components/SectionOrder";
import AtsPanel from "@/components/AtsPanel";
import JobMatchPanel from "@/components/JobMatchPanel";
import { CoverLetterForm, CoverLetterPreview } from "@/components/CoverLetter";
import ImportModal from "@/components/ImportModal";
import {
  emptyResume,
  ResumeData,
  TEMPLATES,
  ACCENTS,
  TemplateId,
  DEFAULT_SECTIONS,
} from "@/types/resume";
import { exportDocx } from "@/lib/exportDocx";
import { weakPhrases, suggestBullets } from "@/lib/bullets";

const STORAGE_KEY = "resume-builder-saved";
type Saved = { id: string; name: string; data: ResumeData };
type Tab = "build" | "cover" | "ats" | "job" | "import";

export default function BuilderPage() {
  const [data, setData] = useState<ResumeData>({ ...emptyResume, sections: [...DEFAULT_SECTIONS] });
  const [saved, setSaved] = useState<Saved[]>([]);
  const [currentId, setCurrentId] = useState<string | null>(null);
  const [tab, setTab] = useState<Tab>("build");
  const [bulletRole, setBulletRole] = useState("");
  const [bulletSuggestions, setBulletSuggestions] = useState<string[]>([]);

  useEffect(() => {
    try {
      const raw = localStorage.getItem(STORAGE_KEY);
      if (raw) setSaved(JSON.parse(raw));
    } catch {}
    // load shared resume from URL hash
    try {
      const m = window.location.hash.match(/r=(.+)/);
      if (m) {
        const parsed = JSON.parse(decodeURIComponent(atob(m[1])));
        setData({ ...emptyResume, ...parsed, sections: parsed.sections || [...DEFAULT_SECTIONS], hidden: parsed.hidden || [] });
      }
    } catch {}
  }, []);

  const persist = (list: Saved[]) => {
    setSaved(list);
    localStorage.setItem(STORAGE_KEY, JSON.stringify(list));
  };

  const saveResume = () => {
    const id = currentId || Math.random().toString(36).slice(2, 9);
    const entry: Saved = { id, name: data.name || "Untitled", data: { ...data } };
    const list = saved.filter((s) => s.id !== id).concat(entry);
    persist(list);
    setCurrentId(id);
    alert("Saved!");
  };

  const loadResume = (s: Saved) => {
    setData({ ...s.data, sections: s.data.sections || [...DEFAULT_SECTIONS], hidden: s.data.hidden || [] });
    setCurrentId(s.id);
  };

  const newResume = () => {
    setData({ ...emptyResume, sections: [...DEFAULT_SECTIONS] });
    setCurrentId(null);
  };

  const deleteResume = (id: string) => {
    persist(saved.filter((s) => s.id !== id));
    if (currentId === id) newResume();
  };

  const downloadPdf = () => window.print();

  const weak = weakPhrases(
    [data.summary, ...data.experience.map((e) => e.description), ...data.projects.map((p) => p.description)].join(" ")
  );

  return (
    <div className="min-h-screen bg-gray-100">
      <header className="bg-white border-b px-4 py-3 flex flex-wrap items-center gap-3 no-print">
        <a href="/" className="font-bold text-lg mr-2">Resume Builder</a>

        <select
          value={data.template}
          onChange={(e) => setData({ ...data, template: e.target.value as TemplateId })}
          className="border rounded px-2 py-1"
        >
          {TEMPLATES.map((t) => (
            <option key={t.id} value={t.id}>{t.name}</option>
          ))}
        </select>

        <div className="flex items-center gap-1">
          {ACCENTS.map((c) => (
            <button
              key={c}
              onClick={() => setData({ ...data, accent: c })}
              className="w-5 h-5 rounded-full border-2"
              style={{ background: c, borderColor: data.accent === c ? "#000" : "transparent" }}
              aria-label={c}
            />
          ))}
        </div>

        <div className="ml-auto flex items-center gap-2 flex-wrap">
          <button onClick={newResume} className="border rounded px-3 py-1 text-sm">New</button>
          <button onClick={saveResume} className="border rounded px-3 py-1 text-sm">Save</button>
          <button onClick={downloadPdf} className="bg-blue-600 text-white px-4 py-2 rounded text-sm">Download PDF</button>
          <button onClick={() => exportDocx(data)} className="border rounded px-3 py-1 text-sm">Download DOCX</button>
          <button onClick={() => {
            const url = window.location.origin + "/builder#r=" + btoa(encodeURIComponent(JSON.stringify(data)));
            navigator.clipboard.writeText(url);
            alert("Share link copied!");
          }} className="border rounded px-3 py-1 text-sm">Share</button>
        </div>
      </header>

      <div className="flex gap-2 px-4 pt-3 no-print">
        {(["build", "cover", "ats", "job", "import"] as Tab[]).map((t) => (
          <button
            key={t}
            onClick={() => setTab(t)}
            className={`px-3 py-1 rounded text-sm ${tab === t ? "bg-blue-600 text-white" : "bg-white border"}`}
          >
            {t === "build" ? "Build" : t === "cover" ? "Cover Letter" : t === "ats" ? "ATS Score" : t === "job" ? "Job Match" : "Import"}
          </button>
        ))}
      </div>

      <div className="flex gap-4 p-4 no-print">
        {saved.length > 0 && (
          <aside className="w-44 shrink-0 bg-white rounded-lg shadow p-3 max-h-[calc(100vh-140px)] overflow-auto">
            <h3 className="font-semibold text-sm mb-2">Saved</h3>
            {saved.map((s) => (
              <div key={s.id} className="flex items-center justify-between mb-1">
                <button onClick={() => loadResume(s)} className="text-sm text-left truncate flex-1 hover:text-blue-600">{s.name}</button>
                <button onClick={() => deleteResume(s.id)} className="text-red-500 text-xs ml-1">x</button>
              </div>
            ))}
          </aside>
        )}

        <main className="flex-1 grid grid-cols-1 lg:grid-cols-2 gap-4">
          <div className="bg-white rounded-lg shadow p-5 overflow-auto max-h-[calc(100vh-140px)] space-y-4">
            {tab === "build" && (
              <>
                <ResumeForm data={data} onChange={setData} />
                <SectionOrder data={data} onChange={setData} />
                {weak.length > 0 && (
                  <div className="text-xs text-yellow-700 bg-yellow-50 border border-yellow-200 rounded p-2">
                    Weak phrases detected: {weak.join(", ")}. Consider stronger verbs.
                  </div>
                )}
                <div className="space-y-2">
                  <div className="flex gap-2">
                    <input
                      className="input"
                      placeholder="Role for bullet suggestions (e.g. software engineer)"
                      value={bulletRole}
                      onChange={(e) => setBulletRole(e.target.value)}
                    />
                    <button onClick={() => setBulletSuggestions(suggestBullets(bulletRole))} className="btn-small whitespace-nowrap">Suggest</button>
                  </div>
                  {bulletSuggestions.length > 0 && (
                    <ul className="text-xs space-y-1 text-gray-600 list-disc pl-4">
                      {bulletSuggestions.map((b, i) => <li key={i}>{b}</li>)}
                    </ul>
                  )}
                </div>
              </>
            )}
            {tab === "cover" && <CoverLetterForm data={data} onChange={setData} />}
            {tab === "ats" && <AtsPanel data={data} />}
            {tab === "job" && <JobMatchPanel data={data} />}
            {tab === "import" && (
              <ImportModal
                onImport={(d) => {
                  setData((prev) => ({ ...prev, ...d, sections: prev.sections, hidden: prev.hidden }));
                }}
              />
            )}
          </div>

          <div className="bg-white rounded-lg shadow p-5 overflow-auto max-h-[calc(100vh-140px)]">
            <div id="resume-preview">
              {tab === "cover" ? <CoverLetterPreview data={data} /> : <ResumePreview data={data} />}
            </div>
          </div>
        </main>
      </div>


    </div>
  );
}