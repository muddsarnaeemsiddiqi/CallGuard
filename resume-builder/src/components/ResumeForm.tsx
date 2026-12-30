"use client";

import { ResumeData, Experience, Education, Project } from "@/types/resume";

type Props = {
  data: ResumeData;
  onChange: (data: ResumeData) => void;
};

const uid = () => Math.random().toString(36).slice(2, 9);

export default function ResumeForm({ data, onChange }: Props) {
  const set = (patch: Partial<ResumeData>) => onChange({ ...data, ...patch });

  const addExp = () =>
    set({
      experience: [
        ...data.experience,
        { id: uid(), company: "", role: "", start: "", end: "", description: "" },
      ],
    });
  const updateExp = (id: string, patch: Partial<Experience>) =>
    set({ experience: data.experience.map((e) => (e.id === id ? { ...e, ...patch } : e)) });
  const removeExp = (id: string) =>
    set({ experience: data.experience.filter((e) => e.id !== id) });

  const addEdu = () =>
    set({
      education: [
        ...data.education,
        { id: uid(), school: "", degree: "", start: "", end: "" },
      ],
    });
  const updateEdu = (id: string, patch: Partial<Education>) =>
    set({ education: data.education.map((e) => (e.id === id ? { ...e, ...patch } : e)) });
  const removeEdu = (id: string) =>
    set({ education: data.education.filter((e) => e.id !== id) });

  const addProj = () =>
    set({
      projects: [...data.projects, { id: uid(), name: "", link: "", description: "" }],
    });
  const updateProj = (id: string, patch: Partial<Project>) =>
    set({ projects: data.projects.map((e) => (e.id === id ? { ...e, ...patch } : e)) });
  const removeProj = (id: string) =>
    set({ projects: data.projects.filter((e) => e.id !== id) });

  const onPhoto = (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    const reader = new FileReader();
    reader.onload = () => set({ photo: String(reader.result) });
    reader.readAsDataURL(file);
  };

  return (
    <div className="space-y-6">
      <section>
        <h3 className="font-semibold mb-2">Personal Info</h3>
        <div className="flex items-center gap-4 mb-3">
          {data.photo ? (
            <img src={data.photo} alt="photo" className="w-16 h-16 rounded-full object-cover" />
          ) : (
            <div className="w-16 h-16 rounded-full bg-gray-200 flex items-center justify-center text-gray-400 text-xs">Photo</div>
          )}
          <label className="text-sm text-blue-600 cursor-pointer">
            Upload photo
            <input type="file" accept="image/*" onChange={onPhoto} className="hidden" />
          </label>
          {data.photo && (
            <button type="button" onClick={() => set({ photo: "" })} className="text-red-500 text-sm">Remove</button>
          )}
        </div>
        <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
          <input className="input" placeholder="Full name" value={data.name} onChange={(e) => set({ name: e.target.value })} />
          <input className="input" placeholder="Job title" value={data.title} onChange={(e) => set({ title: e.target.value })} />
          <input className="input" placeholder="Email" value={data.email} onChange={(e) => set({ email: e.target.value })} />
          <input className="input" placeholder="Phone" value={data.phone} onChange={(e) => set({ phone: e.target.value })} />
          <input className="input" placeholder="Location" value={data.location} onChange={(e) => set({ location: e.target.value })} />
          <input className="input" placeholder="Website / LinkedIn" value={data.website} onChange={(e) => set({ website: e.target.value })} />
        </div>
      </section>

      <section>
        <h3 className="font-semibold mb-2">Summary</h3>
        <textarea className="input w-full" rows={3} placeholder="Short professional summary" value={data.summary} onChange={(e) => set({ summary: e.target.value })} />
      </section>

      <section>
        <div className="flex items-center justify-between mb-2">
          <h3 className="font-semibold">Experience</h3>
          <button type="button" onClick={addExp} className="btn-small">+ Add</button>
        </div>
        {data.experience.map((e) => (
          <div key={e.id} className="border rounded p-3 mb-3 space-y-2">
            <div className="grid grid-cols-1 sm:grid-cols-2 gap-2">
              <input className="input" placeholder="Company" value={e.company} onChange={(ev) => updateExp(e.id, { company: ev.target.value })} />
              <input className="input" placeholder="Role" value={e.role} onChange={(ev) => updateExp(e.id, { role: ev.target.value })} />
              <input className="input" placeholder="Start (e.g. Jan 2022)" value={e.start} onChange={(ev) => updateExp(e.id, { start: ev.target.value })} />
              <input className="input" placeholder="End (or Present)" value={e.end} onChange={(ev) => updateExp(e.id, { end: ev.target.value })} />
            </div>
            <textarea className="input w-full" rows={2} placeholder="What did you do?" value={e.description} onChange={(ev) => updateExp(e.id, { description: ev.target.value })} />
            <button type="button" onClick={() => removeExp(e.id)} className="text-red-500 text-sm">Remove</button>
          </div>
        ))}
      </section>

      <section>
        <div className="flex items-center justify-between mb-2">
          <h3 className="font-semibold">Education</h3>
          <button type="button" onClick={addEdu} className="btn-small">+ Add</button>
        </div>
        {data.education.map((e) => (
          <div key={e.id} className="border rounded p-3 mb-3 space-y-2">
            <div className="grid grid-cols-1 sm:grid-cols-2 gap-2">
              <input className="input" placeholder="School / University" value={e.school} onChange={(ev) => updateEdu(e.id, { school: ev.target.value })} />
              <input className="input" placeholder="Degree" value={e.degree} onChange={(ev) => updateEdu(e.id, { degree: ev.target.value })} />
              <input className="input" placeholder="Start" value={e.start} onChange={(ev) => updateEdu(e.id, { start: ev.target.value })} />
              <input className="input" placeholder="End" value={e.end} onChange={(ev) => updateEdu(e.id, { end: ev.target.value })} />
            </div>
            <button type="button" onClick={() => removeEdu(e.id)} className="text-red-500 text-sm">Remove</button>
          </div>
        ))}
      </section>

      <section>
        <div className="flex items-center justify-between mb-2">
          <h3 className="font-semibold">Projects</h3>
          <button type="button" onClick={addProj} className="btn-small">+ Add</button>
        </div>
        {data.projects.map((e) => (
          <div key={e.id} className="border rounded p-3 mb-3 space-y-2">
            <div className="grid grid-cols-1 sm:grid-cols-2 gap-2">
              <input className="input" placeholder="Project name" value={e.name} onChange={(ev) => updateProj(e.id, { name: ev.target.value })} />
              <input className="input" placeholder="Link (optional)" value={e.link} onChange={(ev) => updateProj(e.id, { link: ev.target.value })} />
            </div>
            <textarea className="input w-full" rows={2} placeholder="Description" value={e.description} onChange={(ev) => updateProj(e.id, { description: ev.target.value })} />
            <button type="button" onClick={() => removeProj(e.id)} className="text-red-500 text-sm">Remove</button>
          </div>
        ))}
      </section>

      <section>
        <h3 className="font-semibold mb-2">Skills</h3>
        <textarea className="input w-full" rows={2} placeholder="Comma separated, e.g. React, Node.js, SQL" value={data.skills} onChange={(e) => set({ skills: e.target.value })} />
      </section>

      <section className="grid grid-cols-1 sm:grid-cols-2 gap-3">
        <div>
          <h3 className="font-semibold mb-2">Languages</h3>
          <input className="input" placeholder="English, Urdu, Hindi" value={data.languages} onChange={(e) => set({ languages: e.target.value })} />
        </div>
        <div>
          <h3 className="font-semibold mb-2">Certifications</h3>
          <input className="input" placeholder="AWS, Google, etc." value={data.certifications} onChange={(e) => set({ certifications: e.target.value })} />
        </div>
      </section>
    </div>
  );
}