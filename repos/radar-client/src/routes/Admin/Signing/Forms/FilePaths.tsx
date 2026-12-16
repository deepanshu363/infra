import { Form } from 'react-bootstrap';
import { SET_SIGNING_PIPELINE_PATH } from '../../../../redux/slices/signing';
import { shallowEqual, useDispatch } from 'react-redux';
import { useAppSelector } from '../../../../hooks/useSelector';

export const FilePaths = () => {
  const dispatch = useDispatch();
  const filePaths = useAppSelector(state => state.signing.filePaths, shallowEqual);
  return filePaths.map((path, index) => (
    <Form.Control
      key={index}
      onChange={e => dispatch(SET_SIGNING_PIPELINE_PATH({ Key: index, Value: e.target.value }))}
      placeholder="Path to the file or files to sign"
      style={{ marginBottom: 10 }}
      value={path}
    />
  ));
};
