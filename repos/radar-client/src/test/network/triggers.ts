import { HttpResponse, http } from 'msw';
import { mock_jobs } from '../mocks/jobs';
import { mock_triggers } from '../mocks/triggers';
import { url } from '../url';

export const triggers = [
  http.get(url('JobTriggerConfig/Triggers'), ({ request }) => {
    const url = new URL(request.url);
    const id = Number(url.searchParams.get('productId'));
    if (id === 1) {
      return HttpResponse.json({
        Triggers: [],
        Configs: [],
      });
    } else if (id === 2) {
      return HttpResponse.json('OOPS', { status: 500 });
    } else {
      return HttpResponse.json(mock_triggers);
    }
  }),
  http.get(url('BuildSystemJob/getBuildSystemJobsByConfigId'), () => HttpResponse.json(mock_jobs)),
  http.post(url('jobtriggerconfig/jobtriggerconfig'), () => HttpResponse.json(123)),
  http.post(url('jobtriggerconfig/editjobtriggerconfig'), () => HttpResponse.json(1)),
  http.post(url('jobtriggerconfig/deletejobtriggerconfig'), () => HttpResponse.json('okay')),
];
