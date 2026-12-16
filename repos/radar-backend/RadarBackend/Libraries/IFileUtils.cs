namespace RadarBackend.Libraries
{
    public interface IFileUtils
    {
        string ReadFile(string filePath);
        string ReadResource(string resourceName);
    }
}
