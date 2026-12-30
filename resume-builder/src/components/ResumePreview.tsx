"use client";

import { ResumeData, SECTION_LABELS } from "@/types/resume";

type Props = { data: ResumeData };

const split = (s: string) => s.split(",").map((x) => x.trim()).filter(Boolean);

function renderBold(text: string) {
  const parts = text.split(/(\*\*[^*]+\*\*)/g);
  return parts.map((p, i) =>
    p.startsWith("**") && p.endsWith("**") ? <strong key={i}>{p.slice(2, -2)}</strong> : p
  );
}

function block(key: string, data: ResumeData, accent: string) {
  const skills = split(data.skills);
  const langs = split(data.languages);
  const certs = split(data.certifications);

  switch (key) {
    case "summary":
      if (!data.summary) return null;
      return (
        <section className="rv-section" key={key}>
          <h2 className="rv-h2">Summary</h2>
          <p className="rv-p">{data.summary}</p>
        </section>
      );
    case "experience":
      if (data.experience.length === 0) return null;
      return (
        <section className="rv-section" key={key}>
          <h2 className="rv-h2">Experience</h2>
          {data.experience.map((e) => (
            <div key={e.id} className="rv-item">
              <div className="rv-item-head">
                <strong>{e.role || "Role"}</strong>
                <span>{[e.start, e.end].filter(Boolean).join(" - ")}</span>
              </div>
              <div className="rv-sub">{e.company}</div>
              {e.description && <p className="rv-p">{renderBold(e.description)}</p>}
            </div>
          ))}
        </section>
      );
    case "education":
      if (data.education.length === 0) return null;
      return (
        <section className="rv-section" key={key}>
          <h2 className="rv-h2">Education</h2>
          {data.education.map((e) => (
            <div key={e.id} className="rv-item">
              <div className="rv-item-head">
                <strong>{e.degree || "Degree"}</strong>
                <span>{[e.start, e.end].filter(Boolean).join(" - ")}</span>
              </div>
              <div className="rv-sub">{e.school}</div>
            </div>
          ))}
        </section>
      );
    case "projects":
      if (data.projects.length === 0) return null;
      return (
        <section className="rv-section" key={key}>
          <h2 className="rv-h2">Projects</h2>
          {data.projects.map((e) => (
            <div key={e.id} className="rv-item">
              <div className="rv-item-head">
                <strong>{e.name || "Project"}</strong>
                {e.link && <span className="rv-link">{e.link}</span>}
              </div>
              {e.description && <p className="rv-p">{renderBold(e.description)}</p>}
            </div>
          ))}
        </section>
      );
    case "skills":
      if (skills.length === 0) return null;
      return (
        <section className="rv-section" key={key}>
          <h2 className="rv-h2">Skills</h2>
          <div className="rv-tags">
            {skills.map((s) => (
              <span key={s} className="rv-tag" style={{ borderColor: accent, color: accent }}>{s}</span>
            ))}
          </div>
        </section>
      );
    case "languages":
      if (langs.length === 0) return null;
      return (
        <section className="rv-section" key={key}>
          <h2 className="rv-h2">Languages</h2>
          <p className="rv-p">{langs.join(", ")}</p>
        </section>
      );
    case "certifications":
      if (certs.length === 0) return null;
      return (
        <section className="rv-section" key={key}>
          <h2 className="rv-h2">Certifications</h2>
          <p className="rv-p">{certs.join(", ")}</p>
        </section>
      );
    default:
      return null;
  }
}

export default function ResumePreview({ data }: Props) {
  const accent = data.accent || "#2563eb";
  const t = data.template;
  const sections = (data.sections && data.sections.length ? data.sections : ["summary", "experience", "education", "projects", "skills", "languages", "certifications"])
    .filter((s) => !(data.hidden || []).includes(s));

  const contactLine = [data.email, data.phone, data.location, data.website].filter(Boolean).join("  |  ");
  const skills = split(data.skills);
  const langs = split(data.languages);
  const certs = split(data.certifications);

  // Modern: sidebar holds skills/langs/certs, rest in main
  if (t === "modern") {
    const side = ["skills", "languages", "certifications"].filter((k) => sections.includes(k));
    const main = sections.filter((k) => !side.includes(k));
    return (
      <div className="resume modern" style={{ ["--accent" as any]: accent }}>
        <div className="mod-sidebar" style={{ background: accent }}>
          {data.photo && <img src={data.photo} alt="" className="mod-photo" />}
          <h1 className="mod-name">{data.name || "Your Name"}</h1>
          {data.title && <p className="mod-title">{data.title}</p>}
          <div className="mod-contact">
            {[data.email, data.phone, data.location, data.website].filter(Boolean).map((c, i) => <div key={i}>{c}</div>)}
          </div>
          {side.map((k) => {
            const node = block(k, data, accent);
            if (!node) return null;
            return (
              <section className="mod-sec" key={k}>
                <h2>{SECTION_LABELS[k]}</h2>
                <div className="mod-body">{renderSidebarBody(k, data, skills, langs, certs)}</div>
              </section>
            );
          })}
        </div>
        <div className="mod-main">
          {main.map((k) => block(k, data, accent))}
        </div>
      </div>
    );
  }

  if (t === "creative") {
    return (
      <div className="resume creative" style={{ ["--accent" as any]: accent }}>
        <header className="cr-header" style={{ background: accent }}>
          <div className="cr-row">
            {data.photo && <img src={data.photo} alt="" className="cr-photo" />}
            <div>
              <h1 className="cr-name">{data.name || "Your Name"}</h1>
              {data.title && <p className="cr-title">{data.title}</p>}
              <p className="cr-contact">{contactLine}</p>
            </div>
          </div>
        </header>
        <div className="cr-body">
          {sections.map((k) => block(k, data, accent))}
        </div>
      </div>
    );
  }

  if (t === "professional") {
    const leftKeys = ["skills", "languages", "certifications", "education"].filter((k) => sections.includes(k));
    const rightKeys = sections.filter((k) => !leftKeys.includes(k));
    return (
      <div className="resume professional" style={{ ["--accent" as any]: accent }}>
        <header className="pf-header">
          <div>
            <h1 className="pf-name">{data.name || "Your Name"}</h1>
            {data.title && <p className="pf-title">{data.title}</p>}
          </div>
          <div className="pf-contact">{contactLine}</div>
        </header>
        <div className="pf-grid">
          <div className="pf-left">{leftKeys.map((k) => block(k, data, accent))}</div>
          <div className="pf-right">{rightKeys.map((k) => block(k, data, accent))}</div>
        </div>
      </div>
    );
  }

  if (t === "executive") {
    return (
      <div className="resume executive" style={{ ["--accent" as any]: accent }}>
        <header className="ex-header">
          <h1 className="ex-name">{data.name || "Your Name"}</h1>
          {data.title && <p className="ex-title">{data.title}</p>}
          <p className="ex-contact">{contactLine}</p>
          <div className="ex-rule" style={{ background: accent }} />
        </header>
        {sections.map((k) => block(k, data, accent))}
      </div>
    );
  }

  if (t === "minimal") {
    return (
      <div className="resume minimal" style={{ ["--accent" as any]: accent }}>
        <header className="mn-header">
          <h1 className="mn-name">{data.name || "Your Name"}</h1>
          {data.title && <p className="mn-title">{data.title}</p>}
          <p className="mn-contact">{contactLine}</p>
        </header>
        {sections.map((k) => block(k, data, accent))}
      </div>
    );
  }

  // classic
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
      {sections.map((k) => block(k, data, accent))}
    </div>
  );
}

function renderSidebarBody(key: string, data: ResumeData, skills: string[], langs: string[], certs: string[]) {
  if (key === "skills") return <div className="mod-tags">{skills.map((s) => <span key={s}>{s}</span>)}</div>;
  if (key === "languages") return <p>{langs.join(", ")}</p>;
  if (key === "certifications") return <p>{certs.join(", ")}</p>;
  return null;
}