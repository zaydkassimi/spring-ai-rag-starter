"use client";

import {
  useCallback,
  useEffect,
  useRef,
  useState,
  type ChangeEvent,
  type DragEvent,
  type ReactNode,
} from "react";

import {
  apiErrorMessage,
  fetchDocuments,
  uploadDocument,
  type DocumentInfo,
} from "@/lib/api";

// Matches the backend multipart limit (spring.servlet.multipart.max-file-size).
const MAX_FILE_SIZE_BYTES = 10 * 1024 * 1024;
const ACCEPTED_EXTENSIONS = ".pdf,.txt,.md";

function formatUploadDate(isoTimestamp: string): string {
  const date = new Date(isoTimestamp);
  return Number.isNaN(date.getTime()) ? isoTimestamp : date.toLocaleString();
}

export default function DocumentsPanel() {
  // null until the first list request finishes, so the empty state never
  // flashes before data arrives and refreshes never blank the list.
  const [documents, setDocuments] = useState<DocumentInfo[] | null>(null);
  const [listError, setListError] = useState<string | null>(null);
  const [uploadError, setUploadError] = useState<string | null>(null);
  const [isUploading, setIsUploading] = useState(false);
  const [progress, setProgress] = useState(0);
  const [isDragActive, setIsDragActive] = useState(false);
  const fileInputRef = useRef<HTMLInputElement>(null);

  const refreshDocuments = useCallback(async () => {
    try {
      setDocuments(await fetchDocuments());
      setListError(null);
    } catch (error) {
      setListError(apiErrorMessage(error));
    }
  }, []);

  useEffect(() => {
    void refreshDocuments();
  }, [refreshDocuments]);

  const uploadFile = async (file: File) => {
    if (isUploading) {
      return;
    }
    setUploadError(null);
    if (file.size > MAX_FILE_SIZE_BYTES) {
      setUploadError("File is too large. The maximum size is 10 MB.");
      return;
    }
    setIsUploading(true);
    setProgress(0);
    try {
      await uploadDocument(file, setProgress);
      await refreshDocuments();
    } catch (error) {
      setUploadError(apiErrorMessage(error));
    } finally {
      setIsUploading(false);
    }
  };

  const handleDrop = (event: DragEvent<HTMLDivElement>) => {
    event.preventDefault();
    setIsDragActive(false);
    const file = event.dataTransfer.files[0];
    if (file) {
      void uploadFile(file);
    }
  };

  const handleFileInputChange = (event: ChangeEvent<HTMLInputElement>) => {
    const file = event.target.files?.[0];
    // Reset so picking the same file again fires change.
    event.target.value = "";
    if (file) {
      void uploadFile(file);
    }
  };

  const openFilePicker = () => {
    fileInputRef.current?.click();
  };

  const documentCount = documents?.length ?? 0;

  let listContent: ReactNode;
  if (listError !== null) {
    listContent = (
      <p
        role="alert"
        className="rounded-lg border border-red-900 bg-red-950/60 px-4 py-6 text-center text-xs text-red-400"
      >
        {listError}
      </p>
    );
  } else if (documents === null) {
    listContent = (
      <p className="rounded-lg border border-zinc-800 bg-zinc-950/50 px-4 py-6 text-center text-sm text-zinc-500">
        Loading documents...
      </p>
    );
  } else if (documents.length === 0) {
    listContent = (
      <p className="rounded-lg border border-zinc-800 bg-zinc-950/50 px-4 py-6 text-center text-sm text-zinc-500">
        No documents yet. Upload a PDF, TXT, or MD file to get started.
      </p>
    );
  } else {
    listContent = (
      <ul className="divide-y divide-zinc-800 rounded-lg border border-zinc-800">
        {documents.map((entry) => (
          <li key={entry.source} className="flex items-center justify-between gap-3 px-4 py-3">
            <div className="min-w-0">
              <p className="truncate text-sm font-medium text-zinc-200">{entry.source}</p>
              <p className="mt-0.5 text-xs text-zinc-500">
                {entry.chunks} {entry.chunks === 1 ? "chunk" : "chunks"}
              </p>
            </div>
            <time
              className="shrink-0 text-xs text-zinc-500"
              dateTime={entry.lastUploaded ?? undefined}
            >
              {entry.lastUploaded ? formatUploadDate(entry.lastUploaded) : "Unknown date"}
            </time>
          </li>
        ))}
      </ul>
    );
  }

  return (
    <section
      aria-labelledby="documents-heading"
      className="flex flex-col rounded-xl border border-zinc-800 bg-zinc-900 p-5"
    >
      <div className="mb-4 flex items-center justify-between">
        <h2 id="documents-heading" className="text-base font-semibold text-zinc-100">
          Documents
        </h2>
        <span className="text-xs text-zinc-500">{documentCount} ingested</span>
      </div>

      <div
        role="button"
        tabIndex={0}
        aria-label="Upload a document"
        onClick={openFilePicker}
        onKeyDown={(event) => {
          if (event.key === "Enter" || event.key === " ") {
            event.preventDefault();
            openFilePicker();
          }
        }}
        onDragOver={(event) => {
          event.preventDefault();
          setIsDragActive(true);
        }}
        onDragLeave={() => setIsDragActive(false)}
        onDrop={handleDrop}
        className={`cursor-pointer rounded-lg border-2 border-dashed px-4 py-6 text-center transition ${
          isDragActive
            ? "border-sky-500 bg-sky-500/10"
            : "border-zinc-700 hover:border-zinc-500"
        }`}
      >
        {isUploading ? (
          <div>
            <p className="text-sm text-zinc-300">Uploading... {progress}%</p>
            <div
              className="mt-2 h-1.5 w-full overflow-hidden rounded-full bg-zinc-800"
              role="progressbar"
              aria-valuenow={progress}
              aria-valuemin={0}
              aria-valuemax={100}
            >
              <div
                className="h-full rounded-full bg-sky-500 transition-all"
                style={{ width: `${progress}%` }}
              />
            </div>
          </div>
        ) : (
          <>
            <p className="text-sm font-medium text-zinc-200">
              Drop a file here or click to browse
            </p>
            <p className="mt-1 text-xs text-zinc-500">PDF, TXT, MD, up to 10 MB per file.</p>
          </>
        )}
      </div>

      {/* Outside the click target so the input's own click cannot re-enter it. */}
      <input
        ref={fileInputRef}
        type="file"
        accept={ACCEPTED_EXTENSIONS}
        className="sr-only"
        onChange={handleFileInputChange}
      />

      {uploadError && (
        <p
          role="alert"
          className="mt-3 rounded-lg border border-red-900 bg-red-950/60 px-3 py-2 text-xs text-red-400"
        >
          {uploadError}
        </p>
      )}

      <div className="mt-4">{listContent}</div>
    </section>
  );
}
