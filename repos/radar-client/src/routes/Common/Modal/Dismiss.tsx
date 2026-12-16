import { HIDE_MODAL } from '../../../redux/slices/modals';
import { RootState } from '../../../redux/store';
import { useAppSelector } from '../../../hooks/useSelector';
import { useCallback, useEffect } from 'react';
import { useDispatch } from 'react-redux';

type DismissProps = {
  disabled: (state: RootState) => boolean;
};

export const Dismiss = ({ disabled }: DismissProps) => {
  const dispatch = useDispatch();
  const isDisabled = useAppSelector(disabled);
  const callback = useCallback(
    (event: KeyboardEvent) => {
      if (event.key === 'Escape' && !isDisabled) {
        dispatch(HIDE_MODAL());
      }
    },
    [dispatch, isDisabled],
  );
  useEffect(() => {
    document.addEventListener('keydown', callback);
    return () => {
      document.removeEventListener('keydown', callback);
    };
  }, [isDisabled]);
  return null;
};
