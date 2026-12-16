import { Certs } from './Certs';
import { Configs } from './Configs';
import { Services } from './Services';
import { Types } from './Types';
import { useAppSelector } from '../../../hooks/useSelector';

export const Signing = () => {
  const screen = useAppSelector(state => state.signing.screen);
  if (screen == 'configs') {
    return <Configs />;
  } else if (screen == 'certs') {
    return <Certs />;
  } else if (screen == 'types') {
    return <Types />;
  } else {
    return <Services />;
  }
};
