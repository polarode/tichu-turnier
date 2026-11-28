import axios from 'axios';

import { ApiError, UNKNOWN_ERROR_CODE } from '@/shared/api/api-error.ts';
import { parseProblemDetail } from '@/shared/api/problem-detail.ts';

/**
 * The single axios instance every API slice uses. The base is same-origin (`/`), so
 * requests go to `/api/...` on the host that serves the app. `withCredentials` makes
 * the browser send the httpOnly session cookie; the response interceptor turns any
 * failure into a typed [ApiError] carrying the backend's stable `code`.
 */
export const apiClient = axios.create({
    baseURL: '/',
    withCredentials: true,
    headers: {
        'Content-Type': 'application/json',
    },
});

apiClient.interceptors.response.use(
    (response) => response,
    (error: unknown) => Promise.reject(toApiError(error)),
);

/** Translate any transport failure into a typed [ApiError], preserving a problem `code`. */
export function toApiError(error: unknown): ApiError {
    if (error instanceof ApiError) return error;

    if (axios.isAxiosError(error)) {
        const problem = parseProblemDetail(error.response?.data);
        if (problem) {
            return ApiError.fromProblem(problem, error.response?.status ?? null);
        }
        return new ApiError({
            code: UNKNOWN_ERROR_CODE,
            status: error.response?.status ?? null,
            field: null,
            message: error.message,
        });
    }

    return new ApiError({
        code: UNKNOWN_ERROR_CODE,
        status: null,
        field: null,
        message: 'Unexpected error',
    });
}
