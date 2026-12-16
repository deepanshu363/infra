import { HttpResponse, http } from 'msw';
import { mock_permissions, mock_username } from '../mocks/user';
import { url } from '../url';

export const user = [
  http.get(url('User/GetUsername'), () => HttpResponse.json(mock_username)),
  http.get(url('Membership/LoggedInUserPermissions'), () => HttpResponse.json(mock_permissions)),
];
