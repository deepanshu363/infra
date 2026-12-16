import { epicTester } from '../../../test/epicTester';
import { FETCH_PARAMETERS } from '../../slices/jobs';
import { SET_BRANCH } from '../../slices/webhook';
import { loadParametersEpic } from './loadParametersEpic';

epicTester({ loadParametersEpic }, [
  {
    name: `map from SET_BRANCH to FETCH_PARAMETERS`,
    hot: ['a', { a: SET_BRANCH('DUMMY') }],
    output: ['a', { a: FETCH_PARAMETERS('FROM_WEBHOOK') }],
  },
]);
