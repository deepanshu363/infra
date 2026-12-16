import { HttpResponse, http } from 'msw';
import { mock_docker_images, mock_docker_nodes } from '../mocks/docker';
import { mock_products } from '../mocks/products';
import { url } from '../url';

export const docker = [
  http.get(url('dockerImage/images'), ({ request }) => {
    const url = new URL(request.url);
    const product = url.searchParams.get('productName');
    if (product === 'test_product_2') {
      return HttpResponse.json([]);
    } else if (product === 'test_product_3') {
      return HttpResponse.json('OOPS', { status: 500 });
    } else {
      return HttpResponse.json(mock_docker_images);
    }
  }),
  http.get(url('dockerImage/nodes'), () => HttpResponse.json(mock_docker_nodes)),
  http.get(url('product/getAllProducts'), () => HttpResponse.json(mock_products)),
  http.post(url('dockerimage/create'), async ({ request }) => {
    const payload = await request.json();
    return HttpResponse.json(payload);
  }),
  http.post(url('dockerimage/update'), async ({ request }) => {
    const payload = await request.json();
    return HttpResponse.json(payload);
  }),
  http.post(url('dockerimage/delete'), () => HttpResponse.json('okay')),
];
