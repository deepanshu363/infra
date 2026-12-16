import { HttpResponse, http } from 'msw';
import { mock_navigation } from '../mocks/navigation';
import { url } from '../url';

export const navigation = [
  http.get(url('navigation/navigation'), () => HttpResponse.json(mock_navigation)),
];
