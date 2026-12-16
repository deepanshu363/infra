import { TOAST_ERROR } from '../../../redux/slices/toast';
import { useAppSelector } from '../../../hooks/useSelector';
import { useDispatch } from 'react-redux';
import { useEffect } from 'react';
import { useTableContext } from './hooks/useTableContext';
import { WithChildrenProps } from '../../Utility/WithChildrenProps';

/**
 * Displays the table, while also dispatching a toast
 * if an error occurs during the reload of data.
 *
 * The errors during the initial load of data is handles via `WithTableLoading`.
 *
 * @param props The component props
 * @param props.children The children elements to wrap
 */
export const WithError = ({ children }: WithChildrenProps) => {
  const dispatch = useDispatch();
  const { id, selectors } = useTableContext();
  const error = useAppSelector(state => selectors.error(state));
  useEffect(() => {
    if (error) {
      dispatch(
        TOAST_ERROR({
          title: `An error occurred while reloading the ${id}`,
          subtitle: error,
        }),
      );
    }
  }, [dispatch, id, error]);
  return <>{children}</>;
};
