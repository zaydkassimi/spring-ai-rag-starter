// Typed client for the Spring Boot backend.
// Every call targets a relative /api path, which the Next.js rewrite in
// next.config.ts proxies to the backend. The browser never talks to
// localhost:8080 directly, so the backend needs no CORS configuration.

export interface UploadResult {
  source: string;
  chunks: number;
  status: string;
}

export interface DocumentInfo {
  source: string;
  chunks: number;
  lastUploaded: string | null;
}

export interface ChatSource {
  source: string;
  chunkIndex: number;
  excerpt: string;
}

export interface ChatAnswer {
  answer: string;
  sources: ChatSource[];
}

interface ApiErrorBody {
  error: string;
}

export class ApiRequestError extends Error {
  constructor(message: string) {
    super(message);
    this.name = "ApiRequestError";
  }
}

function errorFromBody(bodyText: string, status: number): ApiRequestError {
  try {
    const body = JSON.parse(bodyText) as Partial<ApiErrorBody>;
    if (typeof body.error === "string" && body.error.length > 0) {
      return new ApiRequestError(body.error);
    }
  } catch {
    // Not JSON, for example an error page from a proxy.
  }
  return new ApiRequestError(`Request failed with status ${status}.`);
}

async function toApiError(response: Response): Promise<ApiRequestError> {
  return errorFromBody(await response.text(), response.status);
}

export function apiErrorMessage(error: unknown): string {
  return error instanceof Error ? error.message : "Something went wrong.";
}

export async function fetchDocuments(): Promise<DocumentInfo[]> {
  const response = await fetch("/api/documents");
  if (!response.ok) {
    throw await toApiError(response);
  }
  return (await response.json()) as DocumentInfo[];
}

// XHR instead of fetch so the upload shows real progress percent.
export function uploadDocument(
  file: File,
  onProgress: (percent: number) => void,
): Promise<UploadResult> {
  return new Promise((resolve, reject) => {
    const request = new XMLHttpRequest();
    request.open("POST", "/api/documents");
    request.upload.onprogress = (event) => {
      if (event.lengthComputable) {
        onProgress(Math.round((event.loaded / event.total) * 100));
      }
    };
    request.onload = () => {
      if (request.status < 200 || request.status >= 300) {
        reject(errorFromBody(request.responseText, request.status));
        return;
      }
      try {
        resolve(JSON.parse(request.responseText) as UploadResult);
      } catch {
        reject(new ApiRequestError("The server sent an unexpected response."));
      }
    };
    request.onerror = () =>
      reject(new ApiRequestError("Network error while uploading the file."));
    const form = new FormData();
    form.append("file", file);
    request.send(form);
  });
}

export async function askQuestion(question: string): Promise<ChatAnswer> {
  const response = await fetch("/api/chat", {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ question }),
  });
  if (!response.ok) {
    throw await toApiError(response);
  }
  return (await response.json()) as ChatAnswer;
}
