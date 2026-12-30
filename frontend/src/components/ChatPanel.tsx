"use client";

import { useEffect, useRef, useState, type FormEvent } from "react";

import { apiErrorMessage, askQuestion, type ChatSource } from "@/lib/api";

type ChatMessage =
  | { id: string; role: "user"; text: string }
  | { id: string; role: "assistant"; text: string; sources: ChatSource[] }
  | { id: string; role: "assistant"; text: string; error: true };

const STARTER_QUESTIONS = [
  "What is this document about?",
  "Summarize the key points.",
  "Which facts do the documents mention?",
];

function SourceList({ sources }: { sources: ChatSource[] }) {
  if (sources.length === 0) {
    return <p className="text-xs text-zinc-500">No sources for this answer.</p>;
  }
  return (
    <div className="space-y-2">
      <p className="text-xs font-medium uppercase tracking-wide text-zinc-500">Sources</p>
      {sources.map((source, index) => (
        <div
          key={`${source.source}-${source.chunkIndex}-${index}`}
          className="rounded-lg border border-zinc-800 bg-zinc-950/60 p-3"
        >
          <p className="text-xs font-medium text-zinc-300">
            {source.source}
            <span className="ml-2 font-normal text-zinc-500">chunk {source.chunkIndex}</span>
          </p>
          <p className="mt-1 line-clamp-3 text-xs leading-relaxed text-zinc-500">
            {source.excerpt}
          </p>
        </div>
      ))}
    </div>
  );
}

function MessageRow({ message }: { message: ChatMessage }) {
  if (message.role === "user") {
    return (
      <div className="flex justify-end">
        <div className="max-w-[85%] rounded-lg bg-sky-600 px-3 py-2">
          <p className="whitespace-pre-wrap text-sm text-white">{message.text}</p>
        </div>
      </div>
    );
  }
  if ("error" in message) {
    return (
      <div className="flex justify-start">
        <p className="whitespace-pre-wrap text-sm leading-relaxed text-red-400">
          {message.text}
        </p>
      </div>
    );
  }
  return (
    <div className="flex justify-start">
      <div className="max-w-full">
        <p className="whitespace-pre-wrap text-sm leading-relaxed text-zinc-200">
          {message.text}
        </p>
        <div className="mt-3">
          <SourceList sources={message.sources} />
        </div>
      </div>
    </div>
  );
}

export default function ChatPanel() {
  const [messages, setMessages] = useState<ChatMessage[]>([]);
  const [input, setInput] = useState("");
  const [isLoading, setIsLoading] = useState(false);
  const messagesEndRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    messagesEndRef.current?.scrollIntoView({ behavior: "smooth" });
  }, [messages, isLoading]);

  const sendQuestion = async (question: string) => {
    const trimmed = question.trim();
    if (trimmed === "" || isLoading) {
      return;
    }

    setInput("");
    setIsLoading(true);
    setMessages((previous) => [
      ...previous,
      { id: crypto.randomUUID(), role: "user", text: trimmed },
    ]);

    try {
      const answer = await askQuestion(trimmed);
      setMessages((previous) => [
        ...previous,
        {
          id: crypto.randomUUID(),
          role: "assistant",
          text: answer.answer,
          sources: answer.sources,
        },
      ]);
    } catch (error) {
      setMessages((previous) => [
        ...previous,
        {
          id: crypto.randomUUID(),
          role: "assistant",
          text: apiErrorMessage(error),
          error: true,
        },
      ]);
    } finally {
      setIsLoading(false);
    }
  };

  const handleSubmit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    void sendQuestion(input);
  };

  return (
    <section
      aria-labelledby="chat-heading"
      className="flex flex-col rounded-xl border border-zinc-800 bg-zinc-900 p-5"
    >
      <div className="mb-4 flex items-center justify-between">
        <h2 id="chat-heading" className="text-base font-semibold text-zinc-100">
          Chat
        </h2>
      </div>

      <div className="h-[420px] overflow-y-auto pr-1" aria-live="polite">
        {messages.length === 0 && !isLoading && (
          <div className="flex h-full flex-col justify-center gap-3">
            <p className="text-sm text-zinc-500">Ask a question about your documents.</p>
            <div className="flex flex-wrap gap-2">
              {STARTER_QUESTIONS.map((question) => (
                <button
                  key={question}
                  type="button"
                  onClick={() => void sendQuestion(question)}
                  className="rounded-full border border-zinc-700 bg-zinc-950 px-3 py-1.5 text-xs text-zinc-300 transition hover:border-sky-600 hover:text-sky-400"
                >
                  {question}
                </button>
              ))}
            </div>
          </div>
        )}

        <div className="space-y-5">
          {messages.map((message) => (
            <MessageRow key={message.id} message={message} />
          ))}
          {isLoading && (
            <p className="animate-pulse text-sm text-zinc-500">Thinking...</p>
          )}
        </div>
        <div ref={messagesEndRef} />
      </div>

      <form onSubmit={handleSubmit} className="mt-4 flex gap-2">
        <label htmlFor="chat-question" className="sr-only">
          Question
        </label>
        <input
          id="chat-question"
          type="text"
          value={input}
          onChange={(event) => setInput(event.target.value)}
          placeholder="Ask a question about your documents"
          className="min-w-0 flex-1 rounded-lg border border-zinc-700 bg-zinc-950 px-3 py-2 text-sm text-zinc-100 placeholder:text-zinc-600 focus:border-sky-600 focus:outline-none focus:ring-1 focus:ring-sky-600"
        />
        <button
          type="submit"
          disabled={isLoading || input.trim() === ""}
          className="rounded-lg bg-sky-600 px-4 py-2 text-sm font-medium text-white transition hover:bg-sky-500 disabled:cursor-not-allowed disabled:opacity-50"
        >
          {isLoading ? "Sending..." : "Send"}
        </button>
      </form>
    </section>
  );
}
