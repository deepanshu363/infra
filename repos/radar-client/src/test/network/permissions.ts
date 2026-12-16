import { HttpResponse, http } from 'msw';
import { mock_permissions, mock_product_group, mock_user_group } from '../mocks/permissions';
import { url } from '../url';

export const permissions = [
  http.get(url('Membership/All'), () => HttpResponse.json(mock_permissions)),
  http.get(url('Membership/ProductGroup'), () => HttpResponse.json(mock_product_group)),
  http.get(url('Membership/Group'), () => HttpResponse.json(mock_user_group)),
  http.post(url('membership/productgroup'), () => HttpResponse.json({ Id: 5 })),
  http.post(url('membership/group'), () => HttpResponse.json({ Id: 6 })),
  http.post(url('membership/editproductgroup'), () => HttpResponse.json('okay')),
  http.post(url('membership/editgroup'), () => HttpResponse.json('okay')),
  http.post(url('membership/deleteproductgroup'), () => HttpResponse.json('okay')),
  http.post(url('membership/deletegroup'), () => HttpResponse.json('okay')),
  http.post(url('membership/adduserstoproduct'), () => HttpResponse.json('okay')),
  http.post(url('membership/updateproductgroupuser'), () => HttpResponse.json('okay')),
  http.post(url('membership/removeusersfromproduct'), () => HttpResponse.json('okay')),
  http.post(url('membership/adduserstogroup'), () => HttpResponse.json('okay')),
  http.post(url('membership/removeusersfromgroup'), () => HttpResponse.json('okay')),
  http.post(url('membership/addpermissionstogroup'), () => HttpResponse.json('okay')),
  http.post(url('membership/removepermissionsfromgroup'), () => HttpResponse.json('okay')),
  http.post(url('membership/addpermissionstoproductgroup'), () => HttpResponse.json('okay')),
  http.post(url('membership/removepermissionsfromproductgroup'), () => HttpResponse.json('okay')),
];
