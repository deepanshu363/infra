using Fluid;

namespace RadarBackend.Libraries.impl
{
    public class FluidParserWrapper(IFileUtils _fileUtils) : IFluidParserWrapper
    {
        public string Parse(string templatePath, object model)
        {
            string templateContent = _fileUtils.ReadFile(templatePath);
            // Load the template
            var parser = new FluidParser();
            if (parser.TryParse(templateContent, out IFluidTemplate template, out string error))
            {
                TemplateOptions options = new TemplateOptions();
                var ctx = new TemplateContext(model, options, true);
                return template.Render(ctx);
            }
            else
            {
                throw new ApplicationException(error);
            }
        }
    }
}
