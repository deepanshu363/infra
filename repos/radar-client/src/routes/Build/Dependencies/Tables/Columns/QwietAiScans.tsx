import { Button } from 'react-bootstrap';
import { SHOW_QWIETAI_MODAL } from '../../../../../redux/slices/modals';
import { useDispatch } from 'react-redux';
import { WithCheckoutProps } from './types';
import { ShowIf } from '../../../../Utility/Show';

export const QwietAiScans = ({ checkout }: WithCheckoutProps) => {
  const dispatch = useDispatch();
  return (
    <>
      <ShowIf value={checkout.QwietAIScans.length === 0}>No available scans</ShowIf>
      <ShowIf value={checkout.QwietAIScans.length > 0}>
        <Button
          variant="primary"
          onClick={() => dispatch(SHOW_QWIETAI_MODAL(checkout.QwietAIScans))}
          style={{ marginTop: -5, marginBottom: -4, paddingTop: 4, paddingBottom: 4 }}
        >
          {checkout.QwietAIScans.length} scans
        </Button>
      </ShowIf>
    </>
  );
};
