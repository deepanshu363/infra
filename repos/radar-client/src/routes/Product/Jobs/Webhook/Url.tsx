import CopyToClipboard from 'react-copy-to-clipboard';
import { Button, Col, Row } from 'react-bootstrap';
import { MdContentPaste } from 'react-icons/md';
import { TOAST_INFO } from '../../../../redux/slices/toast';
import { useAppSelector } from '../../../../hooks/useSelector';
import { useDispatch } from 'react-redux';

export const Url = () => {
  const dispatch = useDispatch();
  const url = useAppSelector(state => state.webhook.url);
  return (
    <div>
      <Row>
        <Col md={12}>
          <textarea
            aria-label="url"
            readOnly
            className="border border-gray bg-body text-body"
            style={{
              minHeight: 90,
              minWidth: '100%',
              maxWidth: '100%',
              width: '100%',
              outline: 'none',
              borderRadius: 4,
              padding: 10,
            }}
            value={url}
          />
        </Col>
      </Row>
      <Row>
        <Col md={12}>
          <CopyToClipboard
            text={url}
            onCopy={() => dispatch(TOAST_INFO({ title: 'Copied to clipboard!' }))}
          >
            <Button variant="primary" style={{ width: '100%' }}>
              <MdContentPaste /> Copy to clipboard
            </Button>
          </CopyToClipboard>
        </Col>
      </Row>
    </div>
  );
};
