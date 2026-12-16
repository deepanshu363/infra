export const help = {
  product: (
    <div>
      <p>
        <strong>Product</strong>
      </p>
      <p>
        The product for which this image will be available. Any docker images that specify{' '}
        <code>N/A</code> will be available for all products.
      </p>
    </div>
  ),
  image: (
    <div>
      <p>
        <strong>Image</strong>
      </p>
      <p>The path to your docker image in artifactory.</p>
    </div>
  ),
  labels: (
    <div>
      <p>
        <strong>Labels</strong>
      </p>
      <p>
        A space-separated list of labels to be used in calls to <code>node()</code> in the pipelines
        for your product.
      </p>
    </div>
  ),
  node: (
    <div>
      <p>
        <strong>Node</strong>
      </p>
      <p>
        This is the type of host machine that your image will execute on. Always select the{' '}
        <code>Default</code> node, unless you have special requirements.
      </p>
    </div>
  ),
  x64: (
    <div>
      <p>
        <strong>64 bit</strong>
      </p>
      <p>
        Select <code>Yes</code> for 64 bit images
      </p>
      <p>
        Select <code>No</code> for 32 bit images
      </p>
    </div>
  ),
};
