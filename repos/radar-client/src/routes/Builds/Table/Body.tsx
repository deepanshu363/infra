import { Row } from './Row';
import { shallowEqual } from 'react-redux';
import { useAppSelector } from '../../../hooks/useSelector';

export const Body = () => {
  const builds = useAppSelector(state => state.builds.builds, shallowEqual);
  return <tbody>{builds?.map((b, i) => <Row build={b} key={i} />)}</tbody>;
};
