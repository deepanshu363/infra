import Loading from '../Loading';
import lowerCase from 'lodash/lowerCase';
import { Message } from '../Message';
import { oops } from '../../../utilities/messages';
import { ReactNode } from 'react';
import { RootState } from '../../../redux/store';
import { useAppSelector } from '../../../hooks/useSelector';
import { WithLabel } from './WithLabel';

type LoadingControlProps = {
  name: string;
  help?: ReactNode;
  children: ReactNode;
  loading: (state: RootState) => boolean;
  error: (state: RootState) => string;
};

export const LoadingControl = ({ name, help, children, loading, error }: LoadingControlProps) => {
  const _loading = useAppSelector(loading);
  const _error = useAppSelector(error);
  if (_loading) {
    return (
      <WithLabel name={name} help={help}>
        <Loading item={lowerCase(name)} style={{ padding: 7 }} />
      </WithLabel>
    );
  } else if (_error) {
    return (
      <WithLabel name={name} help={help}>
        <Message variant="danger" style={{ margin: 0 }}>
          <p>{oops(lowerCase(name), 'loading')}</p>
          <small>{_error}</small>
        </Message>
      </WithLabel>
    );
  } else {
    return <>{children}</>;
  }
};
