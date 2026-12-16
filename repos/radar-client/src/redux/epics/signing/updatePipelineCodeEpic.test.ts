import { createSimpleMapTest } from '../../../test/epicTestCreators';
import { epicTester } from '../../../test/epicTester';
import { updatePipelineEpics } from './updatePipelineCodeEpic';
import {
  ADD_SIGNING_PIPELINE_PATH,
  SET_SIGNING_PIPELINE_PATH,
  SHOW_SIGNING_PIPELINE_MODAL,
  UPDATE_SIGNING_PIPELINE_CODE,
} from '../../slices/signing';

const [addPathEpic, showModalEpic, setPathEpic] = updatePipelineEpics;

epicTester({ addPathEpic }, [
  createSimpleMapTest({ ADD_SIGNING_PIPELINE_PATH }, { UPDATE_SIGNING_PIPELINE_CODE }),
]);

epicTester({ showModalEpic }, [
  createSimpleMapTest({ SHOW_SIGNING_PIPELINE_MODAL }, { UPDATE_SIGNING_PIPELINE_CODE }),
]);

epicTester({ setPathEpic }, [
  createSimpleMapTest({ SET_SIGNING_PIPELINE_PATH }, { UPDATE_SIGNING_PIPELINE_CODE }),
]);
