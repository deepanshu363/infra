import { HttpResponse, http } from 'msw';
import { mock_branches, mock_jobs, mock_parameters } from '../mocks/jobs';
import { mock_github_instances } from '../mocks/launchpad';
import { url } from '../url';

export const jobs = [
  http.get(url('BuildSystemJob/getBuildSystemJobs'), ({ request }) => {
    const url = new URL(request.url);
    const product = url.searchParams.get('product');
    if (product === 'test_product_1') {
      return HttpResponse.json([]);
    } else if (product === 'test_product_4') {
      return HttpResponse.json('OOPS', { status: 500 });
    } else {
      return HttpResponse.json(mock_jobs);
    }
  }),
  http.get(url('BuildSystemJob/getBuildSystemJobsByProductId'), ({ request }) => {
    const url = new URL(request.url);
    const product = Number(url.searchParams.get('productId'));
    if (product === 3) {
      return HttpResponse.json([]);
    } else if (product === 4) {
      return HttpResponse.json('OOPS', { status: 500 });
    } else {
      return HttpResponse.json(mock_jobs);
    }
  }),
  http.get(url('JobTriggerConfig/GetJobParameters'), ({ request }) => {
    const url = new URL(request.url);
    const id = url.searchParams.get('id');
    if (id === '1' || id === '4') {
      return HttpResponse.json({ parameters: [] });
    } else if (id === '2' || id === '3') {
      return HttpResponse.json({ parameters: mock_parameters });
    } else {
      return HttpResponse.json('OOPS', { status: 500 });
    }
  }),
  http.get(url('JobTriggerConfig/GetJobBranches'), ({ request }) => {
    const url = new URL(request.url);
    const id = url.searchParams.get('id');
    if (id === '3') {
      return HttpResponse.json([]);
    } else if (id === '4') {
      return HttpResponse.json(mock_branches);
    } else {
      return HttpResponse.json('OOPS', { status: 500 });
    }
  }),
  http.get(url('GithubInstance/getAll'), () => HttpResponse.json(mock_github_instances)),
  http.post(url('buildsystemjob/create'), () =>
    HttpResponse.json({ JenkinsUrl: 'http://example.com/' }),
  ),
  http.post(url('buildsystemjob/delete'), () => HttpResponse.json('okay')),
  http.post(url('buildsystemjob/update'), () =>
    HttpResponse.json({ JenkinsUrl: 'http://example.com/' }),
  ),
];
