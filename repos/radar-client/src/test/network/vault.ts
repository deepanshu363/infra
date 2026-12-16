import { Credential } from '../../redux/slices/vault/types';
import { HttpResponse, http } from 'msw';
import { mock_credentials } from '../mocks/vault';
import { url } from '../url';

export const vault = [
  http.get(url('Credential/All'), ({ request }) => {
    const url = new URL(request.url);
    const product = url.searchParams.get('productId');
    if (product === '1') {
      return HttpResponse.json([]);
    } else if (product === '2') {
      return HttpResponse.json(mock_credentials);
    } else if (product === '3') {
      return HttpResponse.json([mock_credentials[2], mock_credentials[2]]);
    } else {
      return HttpResponse.json('OOPS', { status: 500 });
    }
  }),
  http.post(url('credential/create'), async ({ request }) => {
    const payload = (await request.json()) as Credential;
    return HttpResponse.json(payload);
  }),
  http.post(url('credential/update'), async ({ request }) => {
    const payload = (await request.json()) as Credential;
    return HttpResponse.json(payload);
  }),
  http.post(url('credential/delete'), async ({ request }) => {
    const payload = (await request.json()) as Credential;
    return HttpResponse.json(payload);
  }),
];
