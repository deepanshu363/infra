import HighchartsReact from 'highcharts-react-official';
import networkgraph from '../../../../utilities/networkgraph';
import { OPEN_DEPENDENCY_GRAPH_URL } from '../../../../redux/actions/url';
import { SankeyNodeObject } from 'highcharts';
import { shallowEqual, useDispatch } from 'react-redux';
import { useAppSelector } from '../../../../hooks/useSelector';
import { Toolbar } from './Toolbar';

export const DependencyGraph = () => {
  const dispatch = useDispatch();
  const nodes = useAppSelector(state => state.build.graph.data.nodes, shallowEqual);
  const edges = useAppSelector(state => state.build.graph.data.edges, shallowEqual);
  const tooltips = useAppSelector(state => state.build.graph.data.tooltips, shallowEqual);
  const options: Highcharts.Options = {
    credits: { enabled: false },
    chart: { type: 'networkgraph' },
    title: undefined,
    plotOptions: { series: { cursor: 'pointer' } },
    series: [
      {
        name: 'Dependencies',
        type: 'networkgraph',
        marker: {
          radius: 10,
        },
        dataLabels: {
          enabled: true,
          linkFormat: '',
          format: '{point.name}',
        },
        tooltip: {
          nodeFormatter: function () {
            return tooltips[Number(this.id)];
          },
        },
        point: {
          events: {
            click: function () {
              dispatch(OPEN_DEPENDENCY_GRAPH_URL(Number((this as SankeyNodeObject).id)));
            },
          },
        },
        data: edges,
        nodes: nodes,
      },
    ],
  };
  return (
    <div style={{ margin: 15 }} id="dependency-graph">
      <Toolbar />
      <HighchartsReact highcharts={networkgraph()} options={options} />
    </div>
  );
};
