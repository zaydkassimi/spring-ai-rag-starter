import ChatPanel from "@/components/ChatPanel";
import DocumentsPanel from "@/components/DocumentsPanel";

export default function Home() {
  return (
    <main className="mx-auto flex min-h-screen w-full max-w-6xl flex-col px-4 py-8 sm:px-6">
      <header className="mb-8">
        <h1 className="text-2xl font-semibold tracking-tight text-zinc-50">
          spring-ai-rag-starter
        </h1>
        <p className="mt-1 text-sm text-zinc-400">Chat with your PDFs, answers with sources</p>
      </header>
      <div className="grid grid-cols-1 gap-6 lg:grid-cols-2">
        <DocumentsPanel />
        <ChatPanel />
      </div>
    </main>
  );
}
