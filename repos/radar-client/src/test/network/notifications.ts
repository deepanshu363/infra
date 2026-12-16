import { HttpResponse, http } from 'msw';
import { mock_notifications } from '../mocks/notifications';
import { url } from '../url';

export const notifications = [
  http.get(url('notification/subscriptions'), ({ request }) => {
    const url = new URL(request.url);
    const product = url.searchParams.get('productId');
    if (product == '2') {
      return HttpResponse.json('OOPS', { status: 500 });
    }
    return HttpResponse.json(mock_notifications);
  }),
  http.post(url('notification/subscription'), async ({ request }) => {
    const payload = (await request.json()) as any;
    if (payload.NotificationId === 123) {
      return HttpResponse.json('OOPS', { status: 500 });
    } else {
      return HttpResponse.json([]);
    }
  }),
];
