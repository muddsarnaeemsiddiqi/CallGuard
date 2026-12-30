import Link from "next/link";

export default function Home() {
  return (
    <main className="min-h-screen flex flex-col items-center justify-center text-center px-6">
      <h1 className="text-4xl font-bold mb-4">Free Resume Builder</h1>
      <p className="text-gray-600 max-w-xl mb-8">
        Create a professional, ATS-friendly resume in minutes. 6 templates, 7 colors, live preview, PDF & DOCX export. 100% free, no watermark.
      </p>
      <Link href="/builder" className="bg-blue-600 text-white px-6 py-3 rounded-lg text-lg">
        Build My Resume
      </Link>
      <div className="mt-12 grid grid-cols-1 sm:grid-cols-4 gap-4 max-w-4xl">
        <div className="p-4 border rounded"><h3 className="font-semibold mb-1">6 Templates</h3><p className="text-sm text-gray-500">Modern to Executive.</p></div>
        <div className="p-4 border rounded"><h3 className="font-semibold mb-1">ATS Score</h3><p className="text-sm text-gray-500">Live 0-100 check.</p></div>
        <div className="p-4 border rounded"><h3 className="font-semibold mb-1">Job Match</h3><p className="text-sm text-gray-500">Keyword gap analysis.</p></div>
        <div className="p-4 border rounded"><h3 className="font-semibold mb-1">Cover Letter</h3><p className="text-sm text-gray-500">Matching design.</p></div>
      </div>
    </main>
  );
}