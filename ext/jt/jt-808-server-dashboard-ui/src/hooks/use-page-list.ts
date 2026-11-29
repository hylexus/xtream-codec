import { useEffect, useState } from "react";
import useSWR, { type SWRConfiguration } from "swr";

import { Session } from "@/types";
import { request } from "@/utils/request.ts";

type PageListResponse<T> = {
  total: number;
  data: T[];
};

export const usePageList = <T = Session>(
  path: string,
  pageSize?: number,
  extraParams?: Record<string, string | boolean | undefined>,
  options?: Pick<SWRConfiguration, "dedupingInterval">,
) => {
  const [page, setPage] = useState(1);
  const rowsPerPage = pageSize || 10;
  const extraKey = extraParams ? JSON.stringify(extraParams) : "";
  const swrKey = [path, page, rowsPerPage, extraKey] as const;
  const { data, error, isLoading, isValidating, mutate } = useSWR(
    swrKey,
    async () => {
      const response = await request<PageListResponse<T>>({
        path,
        method: "GET",
        params: {
          pageNumber: page,
          pageSize: rowsPerPage,
          ...extraParams,
        },
      });

      return { ...response, receivedAt: Date.now() };
    },
    options,
  );

  const pages = data ? Math.ceil(data.total / rowsPerPage) : 0;
  const lastPage = Math.max(1, pages);

  useEffect(() => {
    if (data && !error && !isValidating && page > lastPage) {
      setPage(lastPage);
    }
  }, [data, error, isValidating, page, lastPage]);

  return {
    page,
    pages,
    tableData: data,
    error,
    isLoading,
    isValidating,
    setPage,
    mutate,
  };
};
