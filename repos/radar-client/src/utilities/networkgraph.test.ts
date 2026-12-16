import networkgraph from './networkgraph';
import { MockedFunction, describe, expect, it, vi } from 'vitest';

vi.mock('highcharts/modules/networkgraph');
vi.mock('highcharts', async original => {
  const actual = (await original()) as object;
  const ng = function () {};
  const pc = function () {};
  ng.prototype.pointClass = pc;
  return {
    default: {
      ...actual,
      wrap: vi.fn(),
      seriesTypes: { networkgraph: ng },
    },
  };
});

describe('networkgraph', () => {
  it('should draw arrows', () => {
    const hc = networkgraph();
    expect(hc.wrap).toHaveBeenCalled();
    const args = (hc.wrap as MockedFunction<typeof hc.wrap>).mock.calls[0];
    expect(args[0]).toBe((hc as any).seriesTypes.networkgraph.prototype.pointClass.prototype);
    expect(args[1]).toBe('getLinkPath');
    expect(typeof args[2]).toBe('function');
    const drawArrows = args[2];
    expect(
      drawArrows.call({ fromNode: { plotX: 0, plotY: 0 }, toNode: { plotX: 0, plotY: 0 } }),
    ).toMatchSnapshot();
    expect(
      drawArrows.call({ fromNode: { plotX: 10, plotY: 20 }, toNode: { plotX: 30, plotY: 50 } }),
    ).toMatchSnapshot();
    expect(
      drawArrows.call({ fromNode: { plotX: 30, plotY: 50 }, toNode: { plotX: 10, plotY: 20 } }),
    ).toMatchSnapshot();
  });
});
