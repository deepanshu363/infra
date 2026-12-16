import { Alert } from 'react-bootstrap';
import { CLOSE_TOAST } from '../../redux/slices/toast';
import { MdCheckCircle, MdClear, MdInfo, MdWarning } from 'react-icons/md';
import { useAppSelector } from '../../hooks/useSelector';
import { useDispatch } from 'react-redux';

type ToastProps = {
  id: number;
};

export const Toast = ({ id }: ToastProps) => {
  const dispatch = useDispatch();
  const toast = useAppSelector(state => state.toast.data.find(toast => toast.id === id));
  if (!toast) {
    return null;
  }
  const icon = {
    info: <MdInfo />,
    success: <MdCheckCircle />,
    danger: <MdWarning />,
  }[toast.style];
  return (
    <Alert
      variant={toast.style}
      onClick={() => dispatch(CLOSE_TOAST(toast.id))}
      className="shadow"
      style={{
        display: 'flex',
        textAlign: 'left',
        cursor: 'pointer',
      }}
    >
      <div style={{ marginRight: 10 }}>{icon}</div>
      <div style={{ flexGrow: 1 }}>
        {toast.title}
        {toast.subtitle ? <div style={{ marginTop: 4, fontSize: 11 }}>{toast.subtitle}</div> : null}
      </div>
      <div style={{ marginLeft: 10 }}>
        <MdClear />
      </div>
    </Alert>
  );
};
