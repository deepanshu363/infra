import { HttpResponse, http } from 'msw';
import { mock_builds } from '../mocks/builds';
import { url } from '../url';

export const builds = [
  http.post(url('build/GetBuildsForComponent'), () => HttpResponse.json(mock_builds)),
  http.post(url('build/GetBuildsForComponentVersion'), () => HttpResponse.json(mock_builds)),
];
