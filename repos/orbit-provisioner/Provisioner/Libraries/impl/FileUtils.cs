namespace Provisioner.Libraries
{
    public class FileUtils : IFileUtils
    {
        public bool Exists(string path)
        {
            return File.Exists(path);
        }
    }
}
