import { HttpResponse, http } from 'msw';
import { mock_products } from '../mocks/products';
import { url } from '../url';

export const products = [
  http.get(url('product/getAllProducts'), () => HttpResponse.json(mock_products)),
  http.get(url('Product/GetProductByShortName'), ({ request }) => {
    const url = new URL(request.url);
    const product_name = url.searchParams.get('shortName');
    const product = mock_products.find(p => p.ProductShortName == product_name);
    return HttpResponse.json(product, { status: product ? 200 : 404 });
  }),
  http.post(url('product/disable'), () => HttpResponse.json('okay')),
  http.post(url('product/updatecankeepnodeonfailure'), () => HttpResponse.json('okay')),
  http.post(url('product/updatemaxvmsize'), () => HttpResponse.json('okay')),
  http.post(url('product/updateactiveflag'), () => HttpResponse.json('okay')),
];
