namespace RadarBackend.Libraries
{
    public interface IFluidParserWrapper
    {
        string Parse(string templatePath, object model);
    }
}
