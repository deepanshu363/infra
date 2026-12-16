import { shallowEqual } from 'react-redux';
import { useAppSelector } from '../../../../hooks/useSelector';

export const Legend = () => {
  const legend = useAppSelector(state => state.build.graph.data.legend, shallowEqual);
  if (!legend) {
    return null;
  }
  return (
    <div style={{ display: 'flex', alignSelf: 'center' }}>
      {legend.map(entry => (
        <div key={entry.group} style={{ marginRight: 15 }}>
          <div
            style={{
              display: 'inline-block',
              verticalAlign: 'top',
              width: 20,
              height: 20,
              background: entry.color,
              borderRadius: 100,
              marginRight: 5,
            }}
          ></div>
          {entry.group}
        </div>
      ))}
    </div>
  );
};
