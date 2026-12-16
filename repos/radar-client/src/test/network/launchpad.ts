import { HttpResponse, http } from 'msw';
import { mock_milestones } from '../mocks/launchpad';
import { url } from '../url';

export const launchpad = [
  http.get(url('build/BuildMilestone'), () => HttpResponse.json(mock_milestones)),
  http.post(url('product/create'), () => HttpResponse.json({ Id: 123 })),
  http.post(url('product/update'), () => HttpResponse.json('okay')),
  http.post(url('component/createconfig'), () => HttpResponse.json({ Id: 1 })),
  http.post(url('component/updateconfig'), () => HttpResponse.json('okay')),
  http.post(url('component/managecomponentversion'), () => HttpResponse.json('okay')),
];
