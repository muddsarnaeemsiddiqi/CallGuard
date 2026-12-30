import { Document, Packer, Paragraph, TextRun, HeadingLevel } from "docx";
import { saveAs } from "file-saver";
import { ResumeData } from "@/types/resume";

export async function exportDocx(data: ResumeData) {
  const children: any[] = [];
  children.push(new Paragraph({ text: data.name || "Resume", heading: HeadingLevel.TITLE }));
  if (data.title) children.push(new Paragraph({ text: data.title }));
  const contact = [data.email, data.phone, data.location, data.website].filter(Boolean).join(" | ");
  if (contact) children.push(new Paragraph({ text: contact }));

  const sections = data.sections && data.sections.length ? data.sections : ["summary", "experience", "education", "projects", "skills", "languages", "certifications"];
  const hidden = data.hidden || [];

  for (const key of sections) {
    if (hidden.includes(key)) continue;
    if (key === "summary" && data.summary) {
      children.push(new Paragraph({ text: "Summary", heading: HeadingLevel.HEADING_2 }));
      children.push(new Paragraph({ text: data.summary }));
    }
    if (key === "experience" && data.experience.length) {
      children.push(new Paragraph({ text: "Experience", heading: HeadingLevel.HEADING_2 }));
      data.experience.forEach((e) => {
        children.push(new Paragraph({ text: `${e.role} — ${e.company}`, bold: true } as any));
        children.push(new Paragraph({ text: [e.start, e.end].filter(Boolean).join(" - "), italics: true } as any));
        if (e.description) children.push(new Paragraph({ text: e.description }));
      });
    }
    if (key === "education" && data.education.length) {
      children.push(new Paragraph({ text: "Education", heading: HeadingLevel.HEADING_2 }));
      data.education.forEach((e) => {
        children.push(new Paragraph({ text: `${e.degree} — ${e.school}`, bold: true } as any));
        children.push(new Paragraph({ text: [e.start, e.end].filter(Boolean).join(" - "), italics: true } as any));
      });
    }
    if (key === "projects" && data.projects.length) {
      children.push(new Paragraph({ text: "Projects", heading: HeadingLevel.HEADING_2 }));
      data.projects.forEach((p) => {
        children.push(new Paragraph({ text: p.name, bold: true } as any));
        if (p.description) children.push(new Paragraph({ text: p.description }));
      });
    }
    if (key === "skills" && data.skills) {
      children.push(new Paragraph({ text: "Skills", heading: HeadingLevel.HEADING_2 }));
      children.push(new Paragraph({ text: data.skills }));
    }
    if (key === "languages" && data.languages) {
      children.push(new Paragraph({ text: "Languages", heading: HeadingLevel.HEADING_2 }));
      children.push(new Paragraph({ text: data.languages }));
    }
    if (key === "certifications" && data.certifications) {
      children.push(new Paragraph({ text: "Certifications", heading: HeadingLevel.HEADING_2 }));
      children.push(new Paragraph({ text: data.certifications }));
    }
  }

  const doc = new Document({ sections: [{ children }] });
  const blob = await Packer.toBlob(doc);
  saveAs(blob, `${data.name || "resume"}.docx`);
}