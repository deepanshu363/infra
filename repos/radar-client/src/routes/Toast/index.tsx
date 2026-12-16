import { shallowEqual } from 'react-redux';
import { Toast } from './Toast';
import { useAppSelector } from '../../hooks/useSelector';

export const Toasts = () => {
  const ids = useAppSelector(state => state.toast.data.map(toast => toast.id), shallowEqual);
  const toasts = ids.map(id => <Toast key={id} id={id} />);
  return (
    <div
      style={{
        maxWidth: 560,
        position: 'fixed',
        margin: '0px auto',
        textAlign: 'center',
        right: 0,
        left: 0,
        top: 20,
        zIndex: 99999,
      }}
    >
      {toasts}
    </div>
  );
};
