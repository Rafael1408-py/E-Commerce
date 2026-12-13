/** Extrai a mensagem amigável do ProblemDetail devolvido pela API. */
export function apiErrorMessage(error, fallback) {
  return error?.response?.data?.detail ?? fallback
}
