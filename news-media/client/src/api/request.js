import { createMediaRequest } from '../../../../shared/http/createMediaRequest.js';

export const request = createMediaRequest(import.meta.env.VITE_API_BASE_URL || '/api');
