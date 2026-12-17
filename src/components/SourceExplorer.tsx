import React, { useEffect, useMemo, useState } from 'react';
import { Copy, Check, Download, Search, FileCode2 } from 'lucide-react';

interface ProjectFileNode {
  relativePath: string;
  sizeBytes: number;
  category: string;
}

export const SourceExplorer: React.FC = () => {
  const [files, setFiles] = useState<ProjectFileNode[]>([]);
  const [selectedCategory, setSelectedCategory] = useState<string>('All');
  const [searchQuery, setSearchQuery] = useState('');
  const [activePath, setActivePath] = useState<string>('');
  const [fileContent, setFileContent] = useState<string>('');
  const [loadingFile, setLoadingFile] = useState(false);
  const [copied, setCopied] = useState(false);

  useEffect(() => {
    fetch('/api/project-files')
      .then((res) => res.json())
      .then((data) => {
        const list: ProjectFileNode[] = data.files || [];
        setFiles(list);
        const defaultTarget =
          list.find((f) => f.relativePath.endsWith('UsageTrackerEngine.kt')) || list[0];
        if (defaultTarget) {
          setActivePath(defaultTarget.relativePath);
        }
      })
      .catch(() => setFiles([]));
  }, []);

  useEffect(() => {
    if (!activePath) return;
    setLoadingFile(true);
    fetch(`/api/project-file?path=${encodeURIComponent(activePath)}`)
      .then((res) => res.json())
      .then((data) => {
        setFileContent(data.content || '');
      })
      .catch(() => setFileContent('// Unable to load file content'))
      .finally(() => setLoadingFile(false));
  }, [activePath]);

  const categories = useMemo(() => {
    const unique = Array.from(new Set(files.map((f) => f.category)));
    return ['All', ...unique];
  }, [files]);

  const filteredFiles = useMemo(() => {
    return files.filter((f) => {
      const catMatch = selectedCategory === 'All' || f.category === selectedCategory;
      const qMatch =
        !searchQuery.trim() ||
        f.relativePath.toLowerCase().includes(searchQuery.trim().toLowerCase());
      return catMatch && qMatch;
    });
  }, [files, selectedCategory, searchQuery]);

  const handleCopy = async () => {
    if (!fileContent) return;
    await navigator.clipboard.writeText(fileContent);
    setCopied(true);
    setTimeout(() => setCopied(false), 1800);
  };

  const handleDownloadSingle = () => {
    if (!fileContent || !activePath) return;
    const blob = new Blob([fileContent], { type: 'text/plain;charset=utf-8' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = activePath.split('/').pop() || 'source.txt';
    a.click();
    URL.revokeObjectURL(url);
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-col md:flex-row md:items-center justify-between gap-4">
        <div className="flex flex-wrap items-center gap-1.5">
          {categories.map((cat) => (
            <button
              key={cat}
              type="button"
              onClick={() => setSelectedCategory(cat)}
              className={`px-3 py-1.5 text-xs font-medium rounded-lg transition-colors whitespace-nowrap shrink-0 cursor-pointer ${
                selectedCategory === cat
                  ? 'bg-[#7C3AED] text-white'
                  : 'bg-slate-100 dark:bg-white/5 text-slate-700 dark:text-slate-300 hover:bg-slate-200 dark:hover:bg-white/10'
              }`}
            >
              {cat}
            </button>
          ))}
        </div>

        <div className="relative w-full md:w-72">
          <Search className="w-4 h-4 text-slate-400 absolute left-3 top-1/2 -translate-y-1/2" />
          <input
            type="text"
            value={searchQuery}
            onChange={(e) => setSearchQuery(e.target.value)}
            placeholder="Filter Kotlin, Gradle, or docs..."
            className="w-full pl-9 pr-3 py-2 text-sm rounded-lg border border-slate-200 dark:border-white/10 bg-white dark:bg-[#11121C] text-slate-900 dark:text-white focus:outline-none focus:ring-2 focus:ring-[#7C3AED]"
          />
        </div>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6 items-stretch">
        <div className="lg:col-span-4 rounded-2xl border border-slate-200 dark:border-white/10 bg-white dark:bg-[#11121C] p-3 max-h-[560px] overflow-y-auto space-y-1">
          {filteredFiles.map((file) => {
            const isSelected = file.relativePath === activePath;
            return (
              <button
                key={file.relativePath}
                type="button"
                onClick={() => setActivePath(file.relativePath)}
                className={`w-full text-left px-3 py-2.5 rounded-xl transition-colors cursor-pointer flex items-center justify-between gap-2 ${
                  isSelected
                    ? 'bg-[#7C3AED]/15 text-[#7C3AED] dark:text-[#C4B5FD]'
                    : 'hover:bg-slate-100 dark:hover:bg-white/5 text-slate-700 dark:text-slate-300'
                }`}
              >
                <div className="min-w-0">
                  <div className="text-xs font-medium truncate">
                    {file.relativePath.split('/').pop()}
                  </div>
                  <div className="text-[11px] text-slate-500 dark:text-slate-400 truncate font-mono">
                    {file.relativePath}
                  </div>
                </div>
                <span className="text-[11px] text-slate-400 font-mono tabular-nums shrink-0">
                  {(file.sizeBytes / 1024).toFixed(1)} KB
                </span>
              </button>
            );
          })}
          {filteredFiles.length === 0 && (
            <div className="p-4 text-sm text-slate-500 dark:text-slate-400">
              No matching files found in android-project.
            </div>
          )}
        </div>

        <div className="lg:col-span-8 rounded-2xl border border-slate-200 dark:border-white/10 bg-[#0D0E17] text-slate-100 flex flex-col overflow-hidden max-h-[560px]">
          <div className="px-4 py-3 border-b border-white/10 flex items-center justify-between gap-4 bg-[#121320]">
            <div className="flex items-center gap-2 min-w-0">
              <FileCode2 className="w-4 h-4 text-[#60A5FA] shrink-0" />
              <span className="text-xs font-mono text-slate-200 truncate">{activePath}</span>
            </div>
            <div className="flex items-center gap-2 shrink-0">
              <button
                type="button"
                onClick={handleCopy}
                className="px-3 py-1.5 text-xs font-medium rounded-lg bg-white/10 hover:bg-white/15 text-slate-100 flex items-center gap-1.5 cursor-pointer whitespace-nowrap"
              >
                {copied ? <Check className="w-3.5 h-3.5 text-emerald-400" /> : <Copy className="w-3.5 h-3.5" />}
                {copied ? 'Copied' : 'Copy'}
              </button>
              <button
                type="button"
                onClick={handleDownloadSingle}
                className="px-3 py-1.5 text-xs font-medium rounded-lg bg-[#2563EB] hover:bg-[#1D4ED8] text-white flex items-center gap-1.5 cursor-pointer whitespace-nowrap"
              >
                <Download className="w-3.5 h-3.5" />
                Save File
              </button>
            </div>
          </div>
          <pre className="p-4 text-xs leading-relaxed font-mono overflow-auto flex-1 text-slate-200">
            {loadingFile ? 'Loading source file...' : fileContent}
          </pre>
        </div>
      </div>
    </div>
  );
};
