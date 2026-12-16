import { epicTester } from '../../../test/epicTester';
import { OPEN_DEPENDENCY_GRAPH_URL, OPEN_URL } from '../../actions/url';
import { openDependencyGraphUrlEpic } from './openDependencyGraphUrlEpic';

epicTester({ openDependencyGraphUrlEpic }, [
  {
    name: 'map',
    hot: ['a', { a: OPEN_DEPENDENCY_GRAPH_URL(1) }],
    output: ['a', { a: OPEN_URL('DUMMY') }],
    state: { build: { graph: { data: { urls: [undefined, 'DUMMY'] } } } },
  },
]);
