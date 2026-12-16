import { createSimpleMapTest } from '../../../test/epicTestCreators';
import { epicTester } from '../../../test/epicTester';
import { FETCH_NAVIGATION } from '../../slices/navigation';
import { reloadEpics } from './reloadEpics';
import { DISABLE_PRODUCT_FULFILLED } from '../../slices/product';
import { NAVIGATE } from '../../actions/url';

let index = 0;
epicTester({ reloadEpic: reloadEpics[index++] }, [
  createSimpleMapTest({ DISABLE_PRODUCT_FULFILLED }, { FETCH_NAVIGATION }),
]);

epicTester({ reloadEpic: reloadEpics[index++] }, [
  {
    name: 'map from DISABLE_PRODUCT_FULFILLED to NAVIGATE',
    hot: ['a', { a: DISABLE_PRODUCT_FULFILLED() }],
    output: ['a', { a: NAVIGATE('/') }],
  },
]);
