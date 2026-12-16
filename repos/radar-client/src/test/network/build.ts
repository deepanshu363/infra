import { HttpResponse, http } from 'msw';
import {
  mock_all_dependencies,
  mock_build,
  mock_build_record,
  mock_coverage,
  mock_coverity,
  mock_dependency_graph,
  mock_interop_records,
  mock_milestones,
  mock_parameters,
  mock_promotions,
  mock_protex,
  mock_qwiet,
  mock_test_records,
  mock_verdir,
  mock_empty_build,
  mock_empty_build_record,
} from '../mocks/build';
import { url } from '../url';

export const build = [
  http.get(url('Build/HighLevelBuildReport'), ({ request }) => {
    const url = new URL(request.url);
    const build = url.searchParams.get('buildNumber');
    if (build === '1') {
      return HttpResponse.json(mock_build);
    } else if (build === '2') {
      return HttpResponse.json(mock_empty_build);
    } else {
      return HttpResponse.json('OOPS', { status: 500 });
    }
  }),
  http.get(url('Build/BuildRecord'), ({ request }) => {
    const url = new URL(request.url);
    const build = url.searchParams.get('BuildRecordId');
    if (build === '1') {
      return HttpResponse.json(mock_build_record);
    } else if (build === '2') {
      return HttpResponse.json(mock_empty_build_record);
    } else if (build === '3') {
      return HttpResponse.json(mock_build_record);
    } else {
      return HttpResponse.json('OOPS', { status: 500 });
    }
  }),
  http.get(url('Build/GetParameters'), () => HttpResponse.json(mock_parameters)),
  http.get(url('Build/BuildMilestoneHistory'), () => HttpResponse.json(mock_promotions)),
  http.get(url('Build/BuildMilestoneProgressions'), () => HttpResponse.json(mock_milestones)),
  http.get(url('Bom/BuildDependencyTable'), () => HttpResponse.json(mock_all_dependencies)),
  http.get(url('Bom/BuildDependencyGraph'), () => HttpResponse.json(mock_dependency_graph)),
  http.get(url('VerDir/VerDirResults'), () => HttpResponse.json(mock_verdir)),
  http.get(url('Coverity/CoverityResults'), () => HttpResponse.json(mock_coverity)),
  http.get(url('Test/TestResults'), () => HttpResponse.json(mock_test_records)),
  http.get(url('InterOp/InterOpTestResults'), () => HttpResponse.json(mock_interop_records)),
  http.get(url('CodeCoverage/CodeCoverageResults'), () => HttpResponse.json(mock_coverage)),
  http.get(url('Protex/ProtexResults'), () => HttpResponse.json(mock_protex)),
  http.get(url('QwietAi/Scans'), () => HttpResponse.json(mock_qwiet)),
  http.get(url('Build/ConsoleLog'), ({ request }) => {
    const url = new URL(request.url);
    const build = url.searchParams.get('BuildRecordId');
    if (build === '1') {
      return HttpResponse.text('test console log\nline2\n');
    } else if (build === '2') {
      return HttpResponse.text('');
    } else {
      return HttpResponse.json('OOPS', { status: 500 });
    }
  }),
  http.post(url('build/buildmilestone'), () => HttpResponse.json('okay')),
  http.post(url('build/retainbuildpermanently'), async ({ request }) => {
    const payload = (await request.json()) as any;
    if (payload.BuildRecordId === 1) {
      return HttpResponse.json('OOPS', { status: 500 });
    } else {
      return HttpResponse.json([]);
    }
  }),
  http.post(url('build/rescheduleavscan'), async ({ request }) => {
    const payload = (await request.json()) as any;
    if (payload.BuildRecordId === 1) {
      return HttpResponse.json('OOPS', { status: 500 });
    } else {
      return HttpResponse.json('okay');
    }
  }),
];
