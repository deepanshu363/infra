import { HttpResponse, http } from 'msw';
import { mock_signing_data } from '../mocks/signing';
import { url } from '../url';
import { SigningCertificate, SigningConfig } from '../../redux/slices/signing/types';

export const signing = [
  http.get(url('signing/all'), () => HttpResponse.json(mock_signing_data)),
  http.post(url('signing/createcertificate'), async ({ request }) => {
    const payload = (await request.json()) as SigningCertificate;
    return HttpResponse.json({
      ...payload,
      Id: Math.round(Math.random() * 10000),
    });
  }),
  http.post(url('signing/updatecertificate'), async ({ request }) => {
    const payload = (await request.json()) as SigningCertificate;
    return HttpResponse.json(payload);
  }),
  http.post(url('signing/deletecertificate'), () => HttpResponse.json('okay')),
  http.post(url('signing/createconfig'), async ({ request }) => {
    const payload = (await request.json()) as SigningConfig;
    return HttpResponse.json({
      ...payload,
      Id: Math.round(Math.random() * 10000),
    });
  }),
  http.post(url('signing/updateconfig'), async ({ request }) => {
    const payload = (await request.json()) as SigningConfig;
    return HttpResponse.json(payload);
  }),
  http.post(url('signing/deleteconfig'), () => HttpResponse.json('okay')),
  http.post(url('signing/createservice'), async ({ request }) => {
    const payload = (await request.json()) as SigningConfig;
    return HttpResponse.json({
      ...payload,
      Id: Math.round(Math.random() * 10000),
    });
  }),
  http.post(url('signing/updateservice'), async ({ request }) => {
    const payload = (await request.json()) as SigningConfig;
    return HttpResponse.json(payload);
  }),
  http.post(url('signing/deleteservice'), () => HttpResponse.json('okay')),
  http.post(url('signing/createtype'), async ({ request }) => {
    const payload = (await request.json()) as SigningConfig;
    return HttpResponse.json({
      ...payload,
      Id: Math.round(Math.random() * 10000),
    });
  }),
  http.post(url('signing/updatetype'), async ({ request }) => {
    const payload = (await request.json()) as SigningConfig;
    return HttpResponse.json(payload);
  }),
  http.post(url('signing/deletetype'), () => HttpResponse.json('okay')),
];
