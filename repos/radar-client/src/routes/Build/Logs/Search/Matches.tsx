import { useAppSelector } from '../../../../hooks/useSelector';

/**
 * Displays the number of the current match and the total number of matches
 * for a search query. If the search query is not set, it does not render.
 */
export const Matches = () => {
  const current = useAppSelector(state => state.logs.current);
  const total = useAppSelector(state => state.logs.matches.length);
  const query = useAppSelector(state => Boolean(state.logs.query));
  if (!query) {
    return null;
  }
  return (
    <div className="text-gray" style={{ position: 'absolute', right: 110, top: 7, zIndex: 5 }}>
      {current}/{total}
    </div>
  );
};
