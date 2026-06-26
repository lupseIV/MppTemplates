export interface LoginRequest {
    username: string;
    password: string;
}

export interface LoginResponse {
    username: string;
    message: string;
}

export interface ProblemDetail {
    type: string;
    title: string;
    status: number;
    detail: string;
    instance?: string;
    [key: string]: unknown;
}
