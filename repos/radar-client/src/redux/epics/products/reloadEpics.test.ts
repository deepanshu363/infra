import { createSimpleMapTest } from '../../../test/epicTestCreators';
import { epicTester } from '../../../test/epicTester';
import { FETCH_NAVIGATION } from '../../slices/navigation';
import { reloadEpics } from './reloadEpics';
import { UPDATE_ACTIVE_FLAG_FULFILLED } from '../../slices/products';

let index = 0;
epicTester({ reloadEpic: reloadEpics[index++] }, [
  createSimpleMapTest({ UPDATE_ACTIVE_FLAG_FULFILLED }, { FETCH_NAVIGATION }),
]);
