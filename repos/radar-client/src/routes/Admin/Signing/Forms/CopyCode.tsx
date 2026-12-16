import CopyToClipboard from 'react-copy-to-clipboard';
import { Button } from 'react-bootstrap';
import { TOAST_INFO } from '../../../../redux/slices/toast';
import { useAppSelector } from '../../../../hooks/useSelector';
import { useDispatch } from 'react-redux';

export const CopyCode = () => {
  const dispatch = useDispatch();
  const value = useAppSelector(state => state.signing.code);
  return (
    <CopyToClipboard
      text={value}
      onCopy={() => dispatch(TOAST_INFO({ title: 'Copied to clipboard!' }))}
    >
      <Button variant="primary">Copy to clipboard</Button>
    </CopyToClipboard>
  );
};
