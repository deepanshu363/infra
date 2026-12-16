import Highcharts from 'highcharts';
import ng from 'highcharts/modules/networkgraph';

/**
 * Copy pasted from here: https://jsfiddle.net/BlackLabel/pk8y49qw/
 */
const networkgraph = () => {
  // Load the network graph module
  ng(Highcharts);
  // Custom function to draw arrows on the network edges
  (function (H) {
    H.wrap(
      (H as any).seriesTypes.networkgraph.prototype.pointClass.prototype,
      'getLinkPath',
      function (this: any) {
        var left = this.fromNode,
          right = this.toNode;
        var angle = Math.atan((left.plotX - right.plotX) / (left.plotY - right.plotY));
        if (angle) {
          let path = ['M', left.plotX, left.plotY, right.plotX, right.plotY],
            nextLastPoint = right,
            pointRadius = 50,
            arrowLength = 5,
            arrowWidth = 5;
          if (left.plotY < right.plotY) {
            path.push(
              nextLastPoint.plotX - pointRadius * Math.sin(angle),
              nextLastPoint.plotY - pointRadius * Math.cos(angle),
            );
            path.push(
              nextLastPoint.plotX -
                pointRadius * Math.sin(angle) -
                arrowLength * Math.sin(angle) -
                arrowWidth * Math.cos(angle),
              nextLastPoint.plotY -
                pointRadius * Math.cos(angle) -
                arrowLength * Math.cos(angle) +
                arrowWidth * Math.sin(angle),
            );
            path.push(
              nextLastPoint.plotX - pointRadius * Math.sin(angle),
              nextLastPoint.plotY - pointRadius * Math.cos(angle),
            );
            path.push(
              nextLastPoint.plotX -
                pointRadius * Math.sin(angle) -
                arrowLength * Math.sin(angle) +
                arrowWidth * Math.cos(angle),
              nextLastPoint.plotY -
                pointRadius * Math.cos(angle) -
                arrowLength * Math.cos(angle) -
                arrowWidth * Math.sin(angle),
            );
          } else {
            path.push(
              nextLastPoint.plotX + pointRadius * Math.sin(angle),
              nextLastPoint.plotY + pointRadius * Math.cos(angle),
            );
            path.push(
              nextLastPoint.plotX +
                pointRadius * Math.sin(angle) +
                arrowLength * Math.sin(angle) -
                arrowWidth * Math.cos(angle),
              nextLastPoint.plotY +
                pointRadius * Math.cos(angle) +
                arrowLength * Math.cos(angle) +
                arrowWidth * Math.sin(angle),
            );
            path.push(
              nextLastPoint.plotX + pointRadius * Math.sin(angle),
              nextLastPoint.plotY + pointRadius * Math.cos(angle),
            );
            path.push(
              nextLastPoint.plotX +
                pointRadius * Math.sin(angle) +
                arrowLength * Math.sin(angle) +
                arrowWidth * Math.cos(angle),
              nextLastPoint.plotY +
                pointRadius * Math.cos(angle) +
                arrowLength * Math.cos(angle) -
                arrowWidth * Math.sin(angle),
            );
          }
          return path;
        }
        return [
          ['M', left.plotX || 0, left.plotY || 0],
          ['L', right.plotX || 0, right.plotY || 0],
        ];
      },
    );
  })(Highcharts);
  return Highcharts;
};

export default networkgraph;
