"use client";

import { ResumeData } from "@/types/resume";

type FormProps = { data: ResumeData; onChange: (d: ResumeData) => void };
type PreviewProps = { data: ResumeData };

export function CoverLetterForm({ data, onChange }: FormProps) {
  const generate = () => {
    const text = `Dear Hiring Manager,\n\nI am writing to express my interest in the ${data.title || "open"} position. With my background in ${data.skills.split(",").slice(0, 3).join(", ") || "the field"}, I am confident I can contribute to your team.\n\n${data.summary ? data.summary + "\n\n" : ""}In my recent roles, I have delivered measurable results and collaborated with cross-functional teams. I would welcome the opportunity to bring this experience to your organization.\n\nThank you for your time and consideration. I look forward to the possibility of discussing how I can add value to your team.\n\nSincerely,\n${data.name}`;
    onChange({ ...data, coverLetter: text });
  };

  return (
    <div className="space-y-3">
      <div className="flex items-center justify-between">
        <h3 className="font-semibold">Cover Letter</h3>
        <button onClick={generate} className="btn-small">Generate draft</button>
      </div>
      <textarea
        className="input w-full"
        rows={18}
        placeholder="Write your cover letter here, or click Generate draft..."
        value={data.coverLetter}
        onChange={(e) => onChange({ ...data, coverLetter: e.target.value })}
      />
    </div>
  );
}

export function CoverLetterPreview({ data }: PreviewProps) {
  const accent = data.accent || "#2563eb";
  const contactLine = [data.email, data.phone, data.location, data.website].filter(Boolean).join("  |  ");
  return (
    <div className="resume classic" style={{ ["--accent" as any]: accent }}>
      <header className="cl-header">
        {data.photo && <img src={data.photo} alt="" className="cl-photo" />}
        <div>
          <h1 className="cl-name">{data.name || "Your Name"}</h1>
          {data.title && <p className="cl-title">{data.title}</p>}
          <p className="cl-contact">{contactLine}</p>
        </div>
      </header>
      <div className="rv-p" style={{ whiteSpace: "pre-wrap", marginTop: "1rem" }}>
        {data.coverLetter || "Your cover letter will appear here."}
      </div>
    </div>
  );
}