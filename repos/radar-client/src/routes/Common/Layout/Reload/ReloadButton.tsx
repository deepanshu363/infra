import { HeaderButton } from '../HeaderButton';
import { MdRefresh } from 'react-icons/md';
import { useAppSelector } from '../../../../hooks/useSelector';
import { useDispatch } from 'react-redux';
import { useReloadContext } from './useReloadContext';

/**
 * Reload button show at the top right of the page.
 * See also the `useReload` hook.
 */
export const ReloadButton = () => {
  const dispatch = useDispatch();
  const context = useReloadContext();
  const fetching = useAppSelector(state => {
    return Boolean(context.values?.fetching(state));
  });
  if (context.values === undefined) {
    return null;
  }
  return (
    <HeaderButton
      name="reload"
      disabled={fetching}
      title={`Reload ${context.values.name}`}
      onClick={() => {
        if (!fetching && context.values?.action) {
          dispatch(context.values?.action);
        }
      }}
    >
      <MdRefresh
        style={{ fontSize: 22, margin: 5 }}
        className={fetching ? 'icon-spin' : undefined}
      />
    </HeaderButton>
  );
};
