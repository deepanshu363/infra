import { ADD_SIGNING_PIPELINE_PATH } from '../../../../redux/slices/signing';
import { Button } from 'react-bootstrap';
import { CopyCode } from '../Forms/CopyCode';
import { FaPlus } from 'react-icons/fa';
import { FilePaths } from '../Forms/FilePaths';
import { Message } from '../../../Common/Message';
import { Modal } from '../../../Common/Modal/Modal';
import { useAppSelector } from '../../../../hooks/useSelector';
import { useDispatch } from 'react-redux';

export const SigningPipelineModal = () => {
  const dispatch = useDispatch();
  const config = useAppSelector(state => state.signing.copyModal);
  const code = useAppSelector(state => state.signing.code);
  if (!config) {
    return null;
  }
  return (
    <Modal title="Copy signing pipeline code" submit={<CopyCode />}>
      <Message variant="info">
        Wildcards <code>*</code> and <code>**</code> can be used for matching files.
      </Message>
      <FilePaths />
      <Button
        onClick={() => dispatch(ADD_SIGNING_PIPELINE_PATH())}
        variant="secondary"
        size="sm"
        style={{ width: '100%' }}
      >
        <FaPlus /> Add file path
      </Button>
      <textarea
        aria-label="Pipeline code"
        style={{ marginTop: 15 }}
        readOnly
        className="form-control"
        rows={code.split('\n').length}
        value={code}
      />
    </Modal>
  );
};
