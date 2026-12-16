import { Alert } from 'react-bootstrap';
import { MdInfo } from 'react-icons/md';
import { useAppSelector } from '../../../../hooks/useSelector';

/**
 * Shows an alert for the response to permanently retain a build
 */
export const Response = () => {
  const type = useAppSelector(state => state.modals.milestoneActions?.type);
  if (!type) {
    return null;
  }
  const style = type === 'Error' ? 'danger' : 'warning';
  return (
    <Alert variant={style} style={{ margin: 15 }}>
      <MdInfo /> The server responded with {type.toLowerCase()}s to the request for retaining builds
      permanently
    </Alert>
  );
};
