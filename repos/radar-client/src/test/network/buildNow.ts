import { HttpResponse, http } from 'msw';
import { url } from '../url';

export const buildNow = [
  http.post(url('BuildSystemJob/trigger'), async ({ request }) => {
    const payload = (await request.json()) as any;
    if (payload.Id === 1) {
      return HttpResponse.json({ JobUrl: 'http://example.com/' });
    } else {
      return HttpResponse.json('OOPS', { status: 500 });
    }
  }),
];
