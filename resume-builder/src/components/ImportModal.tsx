"use client";

import { useState } from "react";
import { ResumeData } from "@/types/resume";
import { extractText, parseResumeText } from "@/lib/importResume";

type Props = {
  onImport: (d: Partial<ResumeData>) => void;
};

export default function ImportModal({ onImport }: Props) {
  const [busy, setBusy] = useState(false);
  const [msg, setMsg] = useState("");

  const handle = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    setBusy(true);
    setMsg("Reading file...");
    try {
      const text = await extractText(file);
      const parsed = parseResumeText(text);
      onImport(parsed);
      setMsg("Imported. Review and edit the fields.");
    } catch (err: any) {
      setMsg("Import failed: " + (err?.message || err));
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="space-y-3">
      <p className="text-sm text-gray-600">
        Upload a PDF or TXT resume. Fields will be filled automatically; review and edit.
      </p>
      <input type="file" accept=".pdf,.txt,.docx" onChange={handle} disabled={busy} />
      {msg && <div className="text-sm text-gray-700">{msg}</div>}
    </div>
  );
}