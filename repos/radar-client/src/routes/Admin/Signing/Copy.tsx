import { Button } from 'react-bootstrap';
import { FaRegCopy } from 'react-icons/fa';
import { SHOW_SIGNING_PIPELINE_MODAL } from '../../../redux/slices/signing';
import { SigningConfig } from '../../../redux/slices/signing/types';
import { useDispatch } from 'react-redux';

type CopyProps = {
  config: SigningConfig;
};

export const Copy = ({ config }: CopyProps) => {
  const dispatch = useDispatch();
  return (
    <Button
      size="sm"
      style={{ margin: -5 }}
      onClick={() => dispatch(SHOW_SIGNING_PIPELINE_MODAL(config))}
    >
      <span className="hidden-sm">Pipeline code</span> <FaRegCopy />
    </Button>
  );
};
